package com.msp.fin.krseverance;

import java.math.BigDecimal;

/**
 * Detailed breakdown of a Korean statutory severance pay calculation.
 */
public record SeverancePayResult(
        boolean eligible,
        long employmentDays,
        int threeMonthDays,
        BigDecimal threeMonthTotalWage,
        BigDecimal proratedBonusAndLeave,
        BigDecimal totalIncludedWage,
        BigDecimal averageDailyWage,
        BigDecimal ordinaryDailyWage,
        BigDecimal appliedDailyWage,
        boolean ordinaryWageFloorApplied,
        BigDecimal rawSeverancePay,
        long severancePay
) {
}
