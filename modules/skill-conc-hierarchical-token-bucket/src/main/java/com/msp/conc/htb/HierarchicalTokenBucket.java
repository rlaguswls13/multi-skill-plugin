package com.msp.conc.htb;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;

/**
 * Hierarchical Token Bucket (HTB) multi-tenant traffic shaper.
 *
 * <p>Organizes traffic classes into a parent-child tree where each node has:
 * <ul>
 *   <li>A {@code guaranteedRatePerSecond} (CIR) that it is guaranteed to receive.</li>
 *   <li>A {@code ceilingRatePerSecond} (PIR) that caps its peak rate even when borrowing.</li>
 * </ul>
 * When a child node exhausts its own guaranteed tokens, it may borrow surplus guaranteed tokens
 * from its parent chain as long as neither the child nor any ancestor exceeds its ceiling.
 *
 * <p>All tree operations are thread-safe and atomic across the root-to-leaf path.
 */
public final class HierarchicalTokenBucket {

    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    private final LongSupplier nanoClock;
    private final ReentrantLock lock = new ReentrantLock();
    private final Map<String, BucketNode> nodes = new LinkedHashMap<>();
    private final String rootId;

    public HierarchicalTokenBucket(HtbNodeConfig rootConfig) {
        this(rootConfig, System::nanoTime);
    }

    public HierarchicalTokenBucket(HtbNodeConfig rootConfig, LongSupplier nanoClock) {
        Objects.requireNonNull(rootConfig, "rootConfig must not be null");
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock must not be null");
        long now = this.nanoClock.getAsLong();
        BucketNode root = new BucketNode(rootConfig, null, now);
        this.nodes.put(rootConfig.nodeId(), root);
        this.rootId = rootConfig.nodeId();
    }

    public String rootId() {
        return rootId;
    }

    /**
     * Adds a child traffic class under an existing parent node.
     */
    public void addChild(String parentId, HtbNodeConfig childConfig) {
        Objects.requireNonNull(parentId, "parentId must not be null");
        Objects.requireNonNull(childConfig, "childConfig must not be null");
        lock.lock();
        try {
            BucketNode parent = nodes.get(parentId);
            if (parent == null) {
                throw new IllegalArgumentException("Unknown parent node: " + parentId);
            }
            if (nodes.containsKey(childConfig.nodeId())) {
                throw new IllegalArgumentException("Duplicate nodeId: " + childConfig.nodeId());
            }
            long now = nanoClock.getAsLong();
            BucketNode child = new BucketNode(childConfig, parent, now);
            parent.children.add(child);
            nodes.put(childConfig.nodeId(), child);
        } finally {
            lock.unlock();
        }
    }

    /**
     * Removes a leaf node (cannot remove root or a node that still has children).
     */
    public boolean removeLeaf(String nodeId) {
        Objects.requireNonNull(nodeId, "nodeId must not be null");
        lock.lock();
        try {
            BucketNode node = nodes.get(nodeId);
            if (node == null) {
                return false;
            }
            if (node.parent == null) {
                throw new IllegalArgumentException("Cannot remove root node: " + nodeId);
            }
            if (!node.children.isEmpty()) {
                throw new IllegalStateException("Cannot remove non-leaf node with children: " + nodeId);
            }
            node.parent.children.remove(node);
            nodes.remove(nodeId);
            return true;
        } finally {
            lock.unlock();
        }
    }

    public boolean containsNode(String nodeId) {
        Objects.requireNonNull(nodeId, "nodeId must not be null");
        lock.lock();
        try {
            return nodes.containsKey(nodeId);
        } finally {
            lock.unlock();
        }
    }

    public boolean tryAcquire(String nodeId) {
        return acquireWithDetail(nodeId, 1.0).isAccepted();
    }

    public boolean tryAcquire(String nodeId, double tokens) {
        return acquireWithDetail(nodeId, tokens).isAccepted();
    }

    /**
     * Attempts to acquire {@code tokens} for {@code nodeId}, borrowing from ancestors if needed.
     */
    public HtbAcquireResult acquireWithDetail(String nodeId, double tokens) {
        Objects.requireNonNull(nodeId, "nodeId must not be null");
        if (Double.isNaN(tokens) || Double.isInfinite(tokens) || tokens <= 0.0) {
            throw new IllegalArgumentException("tokens must be finite and > 0");
        }

        lock.lock();
        try {
            BucketNode target = nodes.get(nodeId);
            if (target == null) {
                throw new IllegalArgumentException("Unknown nodeId: " + nodeId);
            }

            long now = nanoClock.getAsLong();
            List<BucketNode> path = collectPathToRoot(target);
            for (BucketNode node : path) {
                node.refill(now);
            }

            // Phase 1: Ceiling check on target and every ancestor up to root
            for (BucketNode node : path) {
                if (node.ceilingTokens + 1e-12 < tokens) {
                    target.rejectedCount++;
                    return HtbAcquireResult.REJECTED_CEILING;
                }
            }

            // Phase 2: Guaranteed vs Borrow check
            if (target.guaranteedTokens + 1e-12 >= tokens) {
                // Satisfied from own guaranteed pool
                target.guaranteedTokens = Math.max(0.0, target.guaranteedTokens - tokens);
                target.ceilingTokens = Math.max(0.0, target.ceilingTokens - tokens);
                for (int i = 1; i < path.size(); i++) {
                    BucketNode ancestor = path.get(i);
                    ancestor.ceilingTokens = Math.max(0.0, ancestor.ceilingTokens - tokens);
                    ancestor.guaranteedTokens = Math.max(0.0, ancestor.guaranteedTokens - tokens);
                }
                target.acceptedGuaranteedCount++;
                return HtbAcquireResult.ACCEPTED_GUARANTEED;
            }

            // Needs borrowing from ancestors
            if (path.size() == 1) {
                // Root node has no parent to borrow from
                target.rejectedCount++;
                return HtbAcquireResult.REJECTED_NO_BORROW_CAPACITY;
            }

            double ownAvailable = Math.max(0.0, target.guaranteedTokens);
            double deficit = tokens - ownAvailable;

            // Check if ancestors have enough borrowable guaranteed tokens
            double borrowable = 0.0;
            for (int i = 1; i < path.size(); i++) {
                borrowable += Math.max(0.0, path.get(i).guaranteedTokens);
            }
            if (borrowable + 1e-12 < deficit) {
                target.rejectedCount++;
                return HtbAcquireResult.REJECTED_NO_BORROW_CAPACITY;
            }

            // Phase 3: Commit borrowing atomically
            target.guaranteedTokens = 0.0;
            target.ceilingTokens = Math.max(0.0, target.ceilingTokens - tokens);

            double remainingDeficit = deficit;
            for (int i = 1; i < path.size(); i++) {
                BucketNode ancestor = path.get(i);
                ancestor.ceilingTokens = Math.max(0.0, ancestor.ceilingTokens - tokens);
                double borrowedHere = Math.min(ancestor.guaranteedTokens, remainingDeficit);
                ancestor.guaranteedTokens = Math.max(0.0, ancestor.guaranteedTokens - Math.max(borrowedHere, Math.min(ancestor.guaranteedTokens, tokens)));
                remainingDeficit = Math.max(0.0, remainingDeficit - borrowedHere);
            }
            target.acceptedBorrowedCount++;
            return HtbAcquireResult.ACCEPTED_BORROWED;
        } finally {
            lock.unlock();
        }
    }

    public HtbSnapshot snapshot(String nodeId) {
        Objects.requireNonNull(nodeId, "nodeId must not be null");
        lock.lock();
        try {
            BucketNode node = nodes.get(nodeId);
            if (node == null) {
                throw new IllegalArgumentException("Unknown nodeId: " + nodeId);
            }
            node.refill(nanoClock.getAsLong());
            return node.toSnapshot();
        } finally {
            lock.unlock();
        }
    }

    public Map<String, HtbSnapshot> allSnapshots() {
        lock.lock();
        try {
            long now = nanoClock.getAsLong();
            Map<String, HtbSnapshot> result = new LinkedHashMap<>();
            for (BucketNode node : nodes.values()) {
                node.refill(now);
                result.put(node.config.nodeId(), node.toSnapshot());
            }
            return Collections.unmodifiableMap(result);
        } finally {
            lock.unlock();
        }
    }

    private List<BucketNode> collectPathToRoot(BucketNode leaf) {
        List<BucketNode> path = new ArrayList<>();
        BucketNode current = leaf;
        while (current != null) {
            path.add(current);
            current = current.parent;
        }
        return path;
    }

    private static final class BucketNode {
        final HtbNodeConfig config;
        final BucketNode parent;
        final List<BucketNode> children = new ArrayList<>();
        double guaranteedTokens;
        double ceilingTokens;
        long lastRefillNanos;
        long acceptedGuaranteedCount;
        long acceptedBorrowedCount;
        long rejectedCount;

        BucketNode(HtbNodeConfig config, BucketNode parent, long nowNanos) {
            this.config = config;
            this.parent = parent;
            this.guaranteedTokens = config.guaranteedBurst();
            this.ceilingTokens = config.ceilingBurst();
            this.lastRefillNanos = nowNanos;
        }

        void refill(long nowNanos) {
            long elapsedNanos = nowNanos - lastRefillNanos;
            if (elapsedNanos <= 0L) {
                return;
            }
            double elapsedSeconds = elapsedNanos / NANOS_PER_SECOND;
            guaranteedTokens = Math.min(
                    config.guaranteedBurst(),
                    guaranteedTokens + elapsedSeconds * config.guaranteedRatePerSecond()
            );
            ceilingTokens = Math.min(
                    config.ceilingBurst(),
                    ceilingTokens + elapsedSeconds * config.ceilingRatePerSecond()
            );
            lastRefillNanos = nowNanos;
        }

        HtbSnapshot toSnapshot() {
            return new HtbSnapshot(
                    config.nodeId(),
                    parent != null ? parent.config.nodeId() : null,
                    guaranteedTokens,
                    ceilingTokens,
                    acceptedGuaranteedCount,
                    acceptedBorrowedCount,
                    rejectedCount
            );
        }
    }
}
