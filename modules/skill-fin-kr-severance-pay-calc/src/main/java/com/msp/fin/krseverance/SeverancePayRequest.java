package com.msp.fin.krseverance;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Input parameters for Korean statutory severance pay calculation.
 *
 * @param employmentDays             total continuous employment days (eligible when {@code >= 365})
 * @param threeMonthTotalWage        total wages paid during the final 3 months prior to termination
 * @param threeMonthDays             exact number of calendar days in the final 3-month period (typically 89..92)
 * @param annualBonus                total annual bonus paid in the final 12 months (prorated by 3/12)
 * @param unusedAnnualLeaveAllowance unused annual leave allowance paid in the final 12 months (prorated by 3/12)
 * @param ordinaryDailyWage          optional ordinary daily wage (통상임금 일급) used as statutory floor; may be null or zero
 * @param roundingMode               rounding mode applied to final KRW severance pay (default {@link RoundingMode#HALF_UP})
 */
public record SeverancePayRequest(
        long employmentDays,
        BigDecimal threeMonthTotalWage,
        int threeMonthDays,
        BigDecimal annualBonus,
        BigDecimal unusedAnnualLeaveAllowance,
        BigDecimal ordinaryDailyWage,
        RoundingMode roundingMode
) {
    public SeverancePayRequest {
        if (employmentDays < 0) {
            throw new IllegalArgumentException("employmentDays must be >= 0");
        }
        Objects.requireNonNull(threeMonthTotalWage, "threeMonthTotalWage must not be null");
        if (threeMonthTotalWage.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("threeMonthTotalWage must be >= 0");
        }
        if (threeMonthDays <= 0) {
            throw new IllegalArgumentException("threeMonthDays must be > 0");
        }
        annualBonus = annualBonus == null ? BigDecimal.ZERO : annualBonus;
        if (annualBonus.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("annualBonus must be >= 0");
        }
        unusedAnnualLeaveAllowance = unusedAnnualLeaveAllowance == null ? BigDecimal.ZERO : unusedAnnualLeaveAllowance;
        if (unusedAnnualLeaveAllowance.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("unusedAnnualLeaveAllowance must be >= 0");
        }
        ordinaryDailyWage = ordinaryDailyWage == null ? BigDecimal.ZERO : ordinaryDailyWage;
        if (ordinaryDailyWage.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("ordinaryDailyWage must be >= 0");
        }
        roundingMode = roundingMode == null ? RoundingMode.HALF_UP : roundingMode;
    }

    /**
     * Builds a request from hire date and termination date (the day after the last working day).
     * Automatically computes {@code employmentDays} and the exact final 3-month calendar day count.
     */
    public static SeverancePayRequest ofDates(
            LocalDate hireDate,
            LocalDate terminationDate,
            BigDecimal threeMonthTotalWage,
            BigDecimal annualBonus,
            BigDecimal unusedAnnualLeaveAllowance,
            BigDecimal ordinaryDailyWage,
            RoundingMode roundingMode
    ) {
        Objects.requireNonNull(hireDate, "hireDate must not be null");
        Objects.requireNonNull(terminationDate, "terminationDate must not be null");
        if (terminationDate.isBefore(hireDate)) {
            throw new IllegalArgumentException("terminationDate must not be before hireDate");
        }
        long employmentDays = ChronoUnit.DAYS.between(hireDate, terminationDate);
        int threeMonthDays = KoreanSeverancePayCalculator.calculateThreeMonthDays(terminationDate);
        return new SeverancePayRequest(
                employmentDays,
                threeMonthTotalWage,
                threeMonthDays,
                annualBonus,
                unusedAnnualLeaveAllowance,
                ordinaryDailyWage,
                roundingMode
        );
    }
}
