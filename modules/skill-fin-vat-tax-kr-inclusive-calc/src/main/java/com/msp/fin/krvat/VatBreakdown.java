package com.msp.fin.krvat;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Immutable result of a Korean VAT calculation guaranteeing {@code supplyPrice + vatAmount == totalAmount}.
 */
public record VatBreakdown(
        long supplyPrice,
        long vatAmount,
        long totalAmount,
        BigDecimal vatRate,
        KrVatRoundingMode roundingMode
) {

    public VatBreakdown {
        Objects.requireNonNull(vatRate, "vatRate must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        if (supplyPrice + vatAmount != totalAmount) {
            throw new IllegalArgumentException(
                    "Invariant violated: supplyPrice(" + supplyPrice + ") + vatAmount(" + vatAmount
                            + ") != totalAmount(" + totalAmount + ")");
        }
    }
}
