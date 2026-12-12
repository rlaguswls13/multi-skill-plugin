package com.msp.fin.krincometax;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Comprehensive Korean income tax calculation report including national tax,
 * 10% local income tax, marginal/effective rates, and per-bracket breakdown.
 */
public record IncomeTaxReport(
        long taxableBase,
        long nationalIncomeTax,
        long localIncomeTax,
        long totalTax,
        BigDecimal marginalRate,
        BigDecimal effectiveRate,
        BigDecimal nationalEffectiveRate,
        int appliedBracketIndex,
        List<BracketAllocation> breakdown) {

    public IncomeTaxReport {
        Objects.requireNonNull(marginalRate, "marginalRate must not be null");
        Objects.requireNonNull(effectiveRate, "effectiveRate must not be null");
        Objects.requireNonNull(nationalEffectiveRate, "nationalEffectiveRate must not be null");
        Objects.requireNonNull(breakdown, "breakdown must not be null");
        breakdown = List.copyOf(breakdown);
    }
}
