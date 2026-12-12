package com.msp.fin.krincometax;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Per-bracket slice of taxable income and tax computed for that slice.
 */
public record BracketAllocation(
        int bracketIndex,
        long taxableAmountInBracket,
        BigDecimal rate,
        long taxAmount) {

    public BracketAllocation {
        Objects.requireNonNull(rate, "rate must not be null");
    }
}
