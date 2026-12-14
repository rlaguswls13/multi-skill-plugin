package com.msp.fin.rounding;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Applies currency-scale financial rounding policies (Banker's HALF_EVEN, HALF_UP, FLOOR, CEILING)
 * and distributes indivisible penny/won remainders deterministically so sums reconcile exactly.
 */
public final class BankersRoundingPolicy {

    private final int scale;
    private final RoundingMode roundingMode;

    public BankersRoundingPolicy(int scale, RoundingMode roundingMode) {
        if (scale < 0) throw new IllegalArgumentException("scale must be >= 0");
        this.scale = scale;
        this.roundingMode = Objects.requireNonNull(roundingMode, "roundingMode");
    }

    public static BankersRoundingPolicy usdBankers() {
        return new BankersRoundingPolicy(2, RoundingMode.HALF_EVEN);
    }

    public static BankersRoundingPolicy krwHalfUp() {
        return new BankersRoundingPolicy(0, RoundingMode.HALF_UP);
    }

    public BigDecimal round(BigDecimal amount) {
        Objects.requireNonNull(amount, "amount");
        return amount.setScale(scale, roundingMode);
    }

    public List<BigDecimal> allocateProportionally(BigDecimal total, List<BigDecimal> weights) {
        Objects.requireNonNull(total, "total");
        Objects.requireNonNull(weights, "weights");
        if (weights.isEmpty()) throw new IllegalArgumentException("weights must not be empty");

        BigDecimal roundedTotal = round(total);
        BigDecimal weightSum = BigDecimal.ZERO;
        for (BigDecimal w : weights) {
            if (w == null || w.signum() < 0) throw new IllegalArgumentException("weights must be non-negative");
            weightSum = weightSum.add(w);
        }
        if (weightSum.signum() == 0) throw new IllegalArgumentException("Sum of weights must be positive");

        BigDecimal unit = BigDecimal.ONE.movePointLeft(scale);
        List<BigDecimal> shares = new ArrayList<>(weights.size());
        BigDecimal allocated = BigDecimal.ZERO;
        for (BigDecimal w : weights) {
            BigDecimal raw = roundedTotal.multiply(w).divide(weightSum, scale, RoundingMode.DOWN);
            shares.add(raw);
            allocated = allocated.add(raw);
        }

        BigDecimal remainder = roundedTotal.subtract(allocated);
        int steps = remainder.abs().divide(unit, 0, RoundingMode.UNNECESSARY).intValueExact();
        BigDecimal stepDelta = remainder.signum() >= 0 ? unit : unit.negate();
        for (int i = 0; i < steps; i++) {
            int idx = i % shares.size();
            shares.set(idx, shares.get(idx).add(stepDelta));
        }
        return shares;
    }
}
