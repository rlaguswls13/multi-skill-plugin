package com.msp.fin.krseverance;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Korean statutory severance pay calculator (근로자퇴직급여 보장법).
 *
 * <p>Statutory formula:
 * <pre>
 *   proratedBonusAndLeave = (annualBonus + unusedAnnualLeaveAllowance) * 3 / 12
 *   averageDailyWage      = (threeMonthTotalWage + proratedBonusAndLeave) / threeMonthDays
 *   appliedDailyWage      = max(averageDailyWage, ordinaryDailyWage)   // 근로기준법 제2조 제2항
 *   severancePay          = appliedDailyWage * 30 * employmentDays / 365
 * </pre>
 *
 * <p>Employees with fewer than 365 continuous employment days are not statutorily eligible
 * ({@code eligible == false} and {@code severancePay == 0}).
 */
public final class KoreanSeverancePayCalculator {

    public static final long STATUTORY_ELIGIBILITY_DAYS = 365L;
    private static final BigDecimal THIRTY_DAYS = BigDecimal.valueOf(30);
    private static final BigDecimal YEAR_DAYS = BigDecimal.valueOf(365);
    private static final BigDecimal THREE = BigDecimal.valueOf(3);
    private static final BigDecimal TWELVE = BigDecimal.valueOf(12);
    private static final int DAILY_WAGE_SCALE = 6;

    private KoreanSeverancePayCalculator() {
    }

    /**
     * Calculates the exact number of calendar days in the 3-month period preceding {@code terminationDate}.
     */
    public static int calculateThreeMonthDays(LocalDate terminationDate) {
        Objects.requireNonNull(terminationDate, "terminationDate must not be null");
        LocalDate threeMonthsPrior = terminationDate.minusMonths(3);
        return (int) ChronoUnit.DAYS.between(threeMonthsPrior, terminationDate);
    }

    /**
     * Calculates statutory severance pay from a validated {@link SeverancePayRequest}.
     */
    public static SeverancePayResult calculate(SeverancePayRequest request) {
        Objects.requireNonNull(request, "request must not be null");

        BigDecimal proratedBonusAndLeave = request.annualBonus()
                .add(request.unusedAnnualLeaveAllowance())
                .multiply(THREE)
                .divide(TWELVE, DAILY_WAGE_SCALE, RoundingMode.HALF_UP);

        BigDecimal totalIncludedWage = request.threeMonthTotalWage().add(proratedBonusAndLeave);
        BigDecimal averageDailyWage = totalIncludedWage.divide(
                BigDecimal.valueOf(request.threeMonthDays()),
                DAILY_WAGE_SCALE,
                RoundingMode.HALF_UP
        );

        boolean floorApplied = request.ordinaryDailyWage().compareTo(averageDailyWage) > 0;
        BigDecimal appliedDailyWage = floorApplied ? request.ordinaryDailyWage() : averageDailyWage;

        boolean eligible = request.employmentDays() >= STATUTORY_ELIGIBILITY_DAYS;
        if (!eligible) {
            return new SeverancePayResult(
                    false,
                    request.employmentDays(),
                    request.threeMonthDays(),
                    request.threeMonthTotalWage(),
                    proratedBonusAndLeave,
                    totalIncludedWage,
                    averageDailyWage,
                    request.ordinaryDailyWage(),
                    appliedDailyWage,
                    floorApplied,
                    BigDecimal.ZERO,
                    0L
            );
        }

        BigDecimal rawSeverancePay = appliedDailyWage
                .multiply(THIRTY_DAYS, MathContext.DECIMAL128)
                .multiply(BigDecimal.valueOf(request.employmentDays()), MathContext.DECIMAL128)
                .divide(YEAR_DAYS, DAILY_WAGE_SCALE, RoundingMode.HALF_UP);

        long severancePay = rawSeverancePay.setScale(0, request.roundingMode()).longValueExact();

        return new SeverancePayResult(
                true,
                request.employmentDays(),
                request.threeMonthDays(),
                request.threeMonthTotalWage(),
                proratedBonusAndLeave,
                totalIncludedWage,
                averageDailyWage,
                request.ordinaryDailyWage(),
                appliedDailyWage,
                floorApplied,
                rawSeverancePay,
                severancePay
        );
    }

    /**
     * Convenience overload using dates and KRW long amounts with {@link RoundingMode#HALF_UP}.
     */
    public static SeverancePayResult calculate(
            LocalDate hireDate,
            LocalDate terminationDate,
            long threeMonthTotalWage,
            long annualBonus,
            long unusedAnnualLeaveAllowance,
            long ordinaryDailyWage
    ) {
        SeverancePayRequest request = SeverancePayRequest.ofDates(
                hireDate,
                terminationDate,
                BigDecimal.valueOf(threeMonthTotalWage),
                BigDecimal.valueOf(annualBonus),
                BigDecimal.valueOf(unusedAnnualLeaveAllowance),
                BigDecimal.valueOf(ordinaryDailyWage),
                RoundingMode.HALF_UP
        );
        return calculate(request);
    }
}
