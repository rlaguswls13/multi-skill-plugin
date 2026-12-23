package com.msp.fin.usagemeter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Pure Java 21 metered usage aggregator and graduated tiered billing calculator.
 */
public final class UsageMeterAggregator {

    /** Graduated tier covering up to maxUnitsInclusive (use Long.MAX_VALUE for unlimited top tier). */
    public record BillingTier(long upToUnits, BigDecimal unitPrice) {
        public BillingTier {
            if (upToUnits <= 0) throw new IllegalArgumentException("upToUnits must be positive");
            Objects.requireNonNull(unitPrice, "unitPrice must not be null");
        }
    }

    private final Map<String, LongAdder> usage = new ConcurrentHashMap<>();

    public void record(String customerId, long units) {
        Objects.requireNonNull(customerId, "customerId must not be null");
        if (units < 0) {
            throw new IllegalArgumentException("units must be non-negative");
        }
        usage.computeIfAbsent(customerId, k -> new LongAdder()).add(units);
    }

    public long totalUnits(String customerId) {
        LongAdder adder = usage.get(customerId);
        return adder == null ? 0L : adder.sum();
    }

    public BigDecimal calculateGraduatedBill(String customerId, List<BillingTier> orderedTiers) {
        long remaining = totalUnits(customerId);
        BigDecimal total = BigDecimal.ZERO;
        long prevCap = 0L;
        for (BillingTier tier : orderedTiers) {
            if (remaining <= 0) break;
            long tierCapacity = tier.upToUnits() == Long.MAX_VALUE
                    ? remaining
                    : Math.max(0L, tier.upToUnits() - prevCap);
            long billable = Math.min(remaining, tierCapacity);
            total = total.add(tier.unitPrice().multiply(BigDecimal.valueOf(billable)));
            remaining -= billable;
            prevCap = tier.upToUnits();
        }
        return total;
    }
}
