package com.msp.fin.tieredpricing;

import java.math.BigDecimal;
import java.util.List;

/**
 * Calculated SaaS pricing quote with total amount, effective unit price, and per-tier line items.
 */
public record PricingQuote(
        PricingModel model,
        long totalUnits,
        BigDecimal totalAmount,
        BigDecimal effectiveUnitPrice,
        List<TierLineItem> lineItems
) {
    public PricingQuote {
        lineItems = List.copyOf(lineItems);
    }
}
