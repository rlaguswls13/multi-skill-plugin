package com.msp.conc.ewmalb;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Routes traffic to the backend node with the lowest Exponentially Weighted Moving Average (EWMA) latency.
 */
public final class EwmaLatencyLoadBalancer<T> {

    private final double alpha;
    private final Map<T, Double> ewmaMs = new LinkedHashMap<>();

    public EwmaLatencyLoadBalancer(List<T> nodes, double alpha, double initialLatencyMs) {
        Objects.requireNonNull(nodes, "nodes must not be null");
        if (nodes.isEmpty() || alpha <= 0.0 || alpha > 1.0 || initialLatencyMs < 0.0) {
            throw new IllegalArgumentException("Invalid nodes, alpha (0,1], or initialLatencyMs");
        }
        this.alpha = alpha;
        for (T n : nodes) {
            ewmaMs.put(n, initialLatencyMs);
        }
    }

    public synchronized void recordLatency(T node, double latencyMs) {
        if (latencyMs < 0.0) {
            throw new IllegalArgumentException("latencyMs must be >= 0");
        }
        Double prev = ewmaMs.get(node);
        if (prev == null) {
            throw new IllegalArgumentException("Unknown node: " + node);
        }
        ewmaMs.put(node, alpha * latencyMs + (1.0 - alpha) * prev);
    }

    public synchronized T selectFastest() {
        T best = null;
        double min = Double.POSITIVE_INFINITY;
        for (var e : ewmaMs.entrySet()) {
            if (e.getValue() < min) {
                min = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }

    public synchronized double currentEwmaMs(T node) {
        Double val = ewmaMs.get(node);
        if (val == null) throw new IllegalArgumentException("Unknown node: " + node);
        return val;
    }
}
