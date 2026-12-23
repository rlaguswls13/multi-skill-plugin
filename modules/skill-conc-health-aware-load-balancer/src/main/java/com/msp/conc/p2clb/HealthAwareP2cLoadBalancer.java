package com.msp.conc.p2clb;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Health-aware Power-of-Two-Choices (P2C) load balancer that picks two candidate nodes
 * and routes to the one with lower combined in-flight load and error penalty.
 */
public final class HealthAwareP2cLoadBalancer<T> {

    private static final class NodeStats {
        final AtomicInteger inflight = new AtomicInteger();
        final AtomicLong successes = new AtomicLong();
        final AtomicLong failures = new AtomicLong();

        double loadScore() {
            long s = successes.get();
            long f = failures.get();
            double errRate = (s + f) == 0 ? 0.0 : (double) f / (s + f);
            return inflight.get() + 1.0 + (errRate * 10.0);
        }
    }

    private final List<T> nodes;
    private final Map<T, NodeStats> stats = new ConcurrentHashMap<>();
    private final Random random;

    public HealthAwareP2cLoadBalancer(List<T> nodes, Random random) {
        Objects.requireNonNull(nodes, "nodes must not be null");
        if (nodes.isEmpty()) {
            throw new IllegalArgumentException("nodes must not be empty");
        }
        this.nodes = List.copyOf(new ArrayList<>(nodes));
        this.random = Objects.requireNonNull(random, "random must not be null");
        for (T n : this.nodes) {
            stats.put(n, new NodeStats());
        }
    }

    public T selectAndAcquire() {
        if (nodes.size() == 1) {
            T single = nodes.get(0);
            stats.get(single).inflight.incrementAndGet();
            return single;
        }
        int i = random.nextInt(nodes.size());
        int j = random.nextInt(nodes.size() - 1);
        if (j >= i) j++;
        T a = nodes.get(i);
        T b = nodes.get(j);
        T chosen = stats.get(a).loadScore() <= stats.get(b).loadScore() ? a : b;
        stats.get(chosen).inflight.incrementAndGet();
        return chosen;
    }

    public void release(T node, boolean succeeded) {
        NodeStats st = stats.get(node);
        if (st == null) return;
        st.inflight.updateAndGet(v -> Math.max(0, v - 1));
        if (succeeded) {
            st.successes.incrementAndGet();
        } else {
            st.failures.incrementAndGet();
        }
    }

    public int inFlightCount(T node) {
        NodeStats st = stats.get(node);
        return st == null ? 0 : st.inflight.get();
    }
}
