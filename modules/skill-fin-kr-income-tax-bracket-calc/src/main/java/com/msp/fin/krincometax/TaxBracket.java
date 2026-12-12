package com.msp.fin.krincometax;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Single progressive income tax bracket: {@code (lowerBoundExclusive, upperBoundInclusive]}.
 * A {@code null} {@code upperBoundInclusive} indicates an open-ended top bracket.
 */
public record TaxBracket(
        long lowerBoundExclusive,
        Long upperBoundInclusive,
        BigDecimal rate,
        long progressiveDeduction) {

    public TaxBracket {
        if (lowerBoundExclusive < 0) {
            throw new IllegalArgumentException("lowerBoundExclusive must be >= 0: " + lowerBoundExclusive);
        }
        if (upperBoundInclusive != null && upperBoundInclusive <= lowerBoundExclusive) {
            throw new IllegalArgumentException(
                    "upperBoundInclusive (" + upperBoundInclusive + ") must be > lowerBoundExclusive (" + lowerBoundExclusive + ")");
        }
        Objects.requireNonNull(rate, "rate must not be null");
        if (rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("rate must be in [0, 1]: " + rate);
        }
        if (progressiveDeduction < 0) {
            throw new IllegalArgumentException("progressiveDeduction must be >= 0: " + progressiveDeduction);
        }
    }

    public boolean contains(long taxableBase) {
        if (taxableBase <= lowerBoundExclusive) {
            return false;
        }
        return upperBoundInclusive == null || taxableBase <= upperBoundInclusive;
    }
}
