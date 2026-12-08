package com.msp.conc.hrwhash;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rendezvous (Highest Random Weight / HRW) distributed node selector supporting:
 * <ul>
 *   <li>Stateless deterministic node selection independent of node ordering</li>
 *   <li>Top-N distinct replica selection</li>
 *   <li>Dynamic node addition and removal with minimal key movement</li>
 *   <li>Logarithmic weighted HRW ({@code score = -weight / ln(u)}) so win probability is strictly proportional to weight</li>
 * </ul>
 */
public final class RendezvousHasher {

    private final ConcurrentHashMap<String, WeightedNode> registry = new ConcurrentHashMap<>();

    public RendezvousHasher() {
    }

    public RendezvousHasher(Collection<WeightedNode> initialNodes) {
        Objects.requireNonNull(initialNodes, "initialNodes must not be null");
        for (WeightedNode node : initialNodes) {
            addNode(node);
        }
    }

    public static RendezvousHasher withNodeIds(Collection<String> nodeIds) {
        Objects.requireNonNull(nodeIds, "nodeIds must not be null");
        RendezvousHasher hasher = new RendezvousHasher();
        for (String id : nodeIds) {
            hasher.addNode(id);
        }
        return hasher;
    }

    public void addNode(String nodeId) {
        addNode(WeightedNode.of(nodeId));
    }

    public void addNode(WeightedNode node) {
        Objects.requireNonNull(node, "node must not be null");
        registry.put(node.id(), node);
    }

    public boolean removeNode(String nodeId) {
        if (nodeId == null || nodeId.isBlank()) {
            return false;
        }
        return registry.remove(nodeId) != null;
    }

    public Set<WeightedNode> nodes() {
        return Set.copyOf(registry.values());
    }

    public int nodeCount() {
        return registry.size();
    }

    public Optional<String> selectNode(String key) {
        return select(key, registry.values());
    }

    public List<String> selectTopN(String key, int n) {
        return selectTopN(key, registry.values(), n);
    }

    /**
     * Stateless selection of the single highest-scoring node for {@code key}.
     */
    public static Optional<String> select(String key, Collection<WeightedNode> nodes) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(nodes, "nodes must not be null");
        if (nodes.isEmpty()) {
            return Optional.empty();
        }
        String bestId = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (WeightedNode node : nodes) {
            Objects.requireNonNull(node, "node element must not be null");
            double score = computeScore(key, node);
            if (bestId == null
                    || score > bestScore
                    || (Double.compare(score, bestScore) == 0 && node.id().compareTo(bestId) < 0)) {
                bestScore = score;
                bestId = node.id();
            }
        }
        return Optional.ofNullable(bestId);
    }

    /**
     * Stateless selection of up to {@code n} distinct highest-scoring replica node IDs for {@code key}.
     */
    public static List<String> selectTopN(String key, Collection<WeightedNode> nodes, int n) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(nodes, "nodes must not be null");
        if (n < 0) {
            throw new IllegalArgumentException("n must be >= 0, got: " + n);
        }
        if (n == 0 || nodes.isEmpty()) {
            return List.of();
        }

        List<ScoredNode> scored = new ArrayList<>(nodes.size());
        for (WeightedNode node : nodes) {
            Objects.requireNonNull(node, "node element must not be null");
            scored.add(new ScoredNode(node.id(), computeScore(key, node)));
        }

        scored.sort(Comparator.comparingDouble(ScoredNode::score).reversed()
                .thenComparing(ScoredNode::id));

        int limit = Math.min(n, scored.size());
        List<String> result = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            result.add(scored.get(i).id());
        }
        return List.copyOf(result);
    }

    /**
     * Computes the weighted HRW score {@code -weight / ln(u)} where {@code u} is uniformly distributed in {@code (0, 1)}.
     */
    static double computeScore(String key, WeightedNode node) {
        long hash64 = sha256PairToLong(key, node.id());
        // Map 53-bit unsigned mantissa to strictly open interval (0.0, 1.0)
        double u = ((hash64 >>> 11) + 0.5) * 0x1.0p-53;
        return -node.weight() / Math.log(u);
    }

    private static long sha256PairToLong(String key, String nodeId) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(key.getBytes(StandardCharsets.UTF_8));
            md.update((byte) 0x00);
            md.update(nodeId.getBytes(StandardCharsets.UTF_8));
            byte[] digest = md.digest();
            long result = 0L;
            for (int i = 0; i < 8; i++) {
                result = (result << 8) | (digest[i] & 0xffL);
            }
            return result;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    private record ScoredNode(String id, double score) {
    }
}
