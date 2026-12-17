package com.msp.time.budgetsplit;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java distributed RPC deadline budget splitter.
 * Allocates remaining time across downstream hops proportionally by weight while reserving overhead margin.
 */
public final class DeadlineBudgetSplitter {

    public record HopSpec(String name, double weight, Duration minTimeout, Duration maxTimeout) {
        public HopSpec {
            if (name == null || name.isBlank()) throw new IllegalArgumentException("name blank");
            if (weight <= 0.0) throw new IllegalArgumentException("weight must be > 0");
            Objects.requireNonNull(minTimeout, "minTimeout");
            Objects.requireNonNull(maxTimeout, "maxTimeout");
            if (minTimeout.isNegative() || maxTimeout.compareTo(minTimeout) < 0) {
                throw new IllegalArgumentException("Invalid min/max timeouts");
            }
        }
    }

    private DeadlineBudgetSplitter() {
    }

    public static Map<String, Duration> split(Duration totalRemaining, Duration reserveOverhead, List<HopSpec> hops) {
        Objects.requireNonNull(totalRemaining, "totalRemaining");
        Objects.requireNonNull(reserveOverhead, "reserveOverhead");
        if (hops == null || hops.isEmpty()) {
            throw new IllegalArgumentException("hops must not be empty");
        }
        long usableMs = Math.max(0L, totalRemaining.minus(reserveOverhead).toMillis());
        double totalWeight = 0.0;
        for (HopSpec h : hops) totalWeight += h.weight();

        Map<String, Duration> allocated = new LinkedHashMap<>();
        long spent = 0L;
        for (int i = 0; i < hops.size(); i++) {
            HopSpec hop = hops.get(i);
            long remainingMs = Math.max(0L, usableMs - spent);
            long share = (i == hops.size() - 1)
                    ? remainingMs
                    : Math.round(usableMs * (hop.weight() / totalWeight));
            long clamped = Math.max(hop.minTimeout().toMillis(), Math.min(hop.maxTimeout().toMillis(), share));
            clamped = Math.min(clamped, remainingMs);
            allocated.put(hop.name(), Duration.ofMillis(clamped));
            spent += clamped;
        }
        return Collections.unmodifiableMap(allocated);
    }
}
