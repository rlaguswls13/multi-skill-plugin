package com.msp.conc.htb;

import java.util.Objects;

/**
 * Configuration for a single node in a Hierarchical Token Bucket (HTB) tree.
 *
 * @param nodeId                  unique identifier of this node
 * @param guaranteedRatePerSecond committed information rate (CIR) in tokens/second (>= 0)
 * @param ceilingRatePerSecond    peak information rate (PIR) in tokens/second (> 0, >= guaranteed)
 * @param guaranteedBurst         max token capacity for guaranteed bucket (>= 0)
 * @param ceilingBurst            max token capacity for ceiling bucket (>= guaranteedBurst, > 0)
 */
public record HtbNodeConfig(
        String nodeId,
        double guaranteedRatePerSecond,
        double ceilingRatePerSecond,
        double guaranteedBurst,
        double ceilingBurst
) {
    public HtbNodeConfig {
        Objects.requireNonNull(nodeId, "nodeId must not be null");
        if (nodeId.isBlank()) {
            throw new IllegalArgumentException("nodeId must not be blank");
        }
        if (Double.isNaN(guaranteedRatePerSecond) || Double.isInfinite(guaranteedRatePerSecond) || guaranteedRatePerSecond < 0.0) {
            throw new IllegalArgumentException("guaranteedRatePerSecond must be finite and >= 0");
        }
        if (Double.isNaN(ceilingRatePerSecond) || Double.isInfinite(ceilingRatePerSecond) || ceilingRatePerSecond <= 0.0) {
            throw new IllegalArgumentException("ceilingRatePerSecond must be finite and > 0");
        }
        if (ceilingRatePerSecond < guaranteedRatePerSecond) {
            throw new IllegalArgumentException("ceilingRatePerSecond must be >= guaranteedRatePerSecond");
        }
        if (Double.isNaN(guaranteedBurst) || Double.isInfinite(guaranteedBurst) || guaranteedBurst < 0.0) {
            throw new IllegalArgumentException("guaranteedBurst must be finite and >= 0");
        }
        if (Double.isNaN(ceilingBurst) || Double.isInfinite(ceilingBurst) || ceilingBurst <= 0.0) {
            throw new IllegalArgumentException("ceilingBurst must be finite and > 0");
        }
        if (ceilingBurst < guaranteedBurst) {
            throw new IllegalArgumentException("ceilingBurst must be >= guaranteedBurst");
        }
    }

    public static HtbNodeConfig of(
            String nodeId,
            double guaranteedRatePerSecond,
            double ceilingRatePerSecond,
            double burstCapacity
    ) {
        return new HtbNodeConfig(
                nodeId,
                guaranteedRatePerSecond,
                ceilingRatePerSecond,
                burstCapacity,
                burstCapacity
        );
    }

    public static HtbNodeConfig root(String nodeId, double ratePerSecond, double burstCapacity) {
        return new HtbNodeConfig(nodeId, ratePerSecond, ratePerSecond, burstCapacity, burstCapacity);
    }
}
