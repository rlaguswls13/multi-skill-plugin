package com.msp.conc.hrwhash;

/**
 * Immutable cluster node descriptor with a positive relative capacity weight.
 *
 * @param id     unique non-blank node identifier
 * @param weight positive finite capacity weight (e.g., 1.0, 2.5)
 */
public record WeightedNode(String id, double weight) {

    public WeightedNode {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("node id must not be null or blank");
        }
        if (!Double.isFinite(weight) || weight <= 0.0) {
            throw new IllegalArgumentException("weight must be finite and > 0.0, got: " + weight);
        }
    }

    public static WeightedNode of(String id) {
        return new WeightedNode(id, 1.0);
    }

    public static WeightedNode of(String id, double weight) {
        return new WeightedNode(id, weight);
    }
}
