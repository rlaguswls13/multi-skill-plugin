package com.msp.time.billingcycle;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Exact daily proration result for a mid-cycle plan upgrade or downgrade.
 */
public record ProrationResult(
        BillingPeriod period,
        LocalDate changeDate,
        long totalDays,
        long usedDays,
        long remainingDays,
        BigDecimal remainingRatio,
        BigDecimal unusedCredit,
        BigDecimal newPlanCharge,
        BigDecimal netAmountDue
) {
}
