package com.msp.fin.tieredpricing;

import java.math.BigDecimal;

/**
 * Single tier breakdown line item in a {@link PricingQuote}.
 */
public record TierLineItem(
        int tierIndex,
        long minUnits,
        Long maxUnits,
        long billedUnits,
        BigDecimal unitPrice,
        BigDecimal flatFee,
        BigDecimal lineTotal
) {
}
