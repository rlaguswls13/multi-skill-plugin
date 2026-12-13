package com.msp.fin.interest;

import java.math.BigDecimal;

/**
 * Result of a simple, compound, or periodic-contribution interest calculation.
 *
 * @param principal           initial principal amount
 * @param totalContributions  total periodic contributions added (zero for lump-sum calculations)
 * @param totalInterest       total interest earned ({@code futureValue - principal - totalContributions})
 * @param futureValue         ending balance rounded to requested scale
 * @param nominalAnnualRate   nominal annual interest rate as decimal (e.g. {@code 0.05} for 5%)
 * @param effectiveAnnualRate effective annual rate (EAR) as decimal (scale 8)
 * @param years               investment duration in years
 * @param frequency           compounding frequency ({@code null} for simple interest)
 */
public record InterestResult(
        BigDecimal principal,
        BigDecimal totalContributions,
        BigDecimal totalInterest,
        BigDecimal futureValue,
        BigDecimal nominalAnnualRate,
        BigDecimal effectiveAnnualRate,
        BigDecimal years,
        CompoundingFrequency frequency
) {
}
