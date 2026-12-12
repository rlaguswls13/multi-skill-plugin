package com.msp.fin.krsocialins;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Configurable Korean 4대보험 statutory rate table and National Pension monthly base floor/cap.
 */
public record SocialInsuranceRates(
        BigDecimal pensionEmployeeRate,
        BigDecimal pensionEmployerRate,
        long pensionMinMonthlyBase,
        long pensionMaxMonthlyBase,
        BigDecimal healthEmployeeRate,
        BigDecimal healthEmployerRate,
        BigDecimal longTermCareRateOfHealth,
        BigDecimal employmentEmployeeRate,
        BigDecimal employmentEmployerRate) {

    public SocialInsuranceRates {
        validateRate(pensionEmployeeRate, "pensionEmployeeRate");
        validateRate(pensionEmployerRate, "pensionEmployerRate");
        validateRate(healthEmployeeRate, "healthEmployeeRate");
        validateRate(healthEmployerRate, "healthEmployerRate");
        validateRate(longTermCareRateOfHealth, "longTermCareRateOfHealth");
        validateRate(employmentEmployeeRate, "employmentEmployeeRate");
        validateRate(employmentEmployerRate, "employmentEmployerRate");
        if (pensionMinMonthlyBase < 0 || pensionMaxMonthlyBase < pensionMinMonthlyBase) {
            throw new IllegalArgumentException(
                    "Invalid pension monthly base range: [" + pensionMinMonthlyBase + ", " + pensionMaxMonthlyBase + "]");
        }
    }

    /**
     * Standard 2025 Korean 4대보험 rate table:
     * <ul>
     *   <li>National Pension (국민연금): 4.5% employee / 4.5% employer, monthly base [390,000 .. 6,170,000] KRW</li>
     *   <li>Health Insurance (건강보험): 3.545% employee / 3.545% employer (total 7.09%)</li>
     *   <li>Long-Term Care (장기요양보험): 12.95% of Health Insurance premium</li>
     *   <li>Employment Insurance (고용보험): 0.9% employee / 1.15% employer (0.9% + 0.25% &lt;150 employees)</li>
     * </ul>
     */
    public static SocialInsuranceRates standard2025() {
        return new SocialInsuranceRates(
                new BigDecimal("0.045"),
                new BigDecimal("0.045"),
                390_000L,
                6_170_000L,
                new BigDecimal("0.03545"),
                new BigDecimal("0.03545"),
                new BigDecimal("0.1295"),
                new BigDecimal("0.009"),
                new BigDecimal("0.0115")
        );
    }

    public SocialInsuranceRates withEmploymentEmployerRate(BigDecimal newEmployerRate) {
        return new SocialInsuranceRates(
                pensionEmployeeRate,
                pensionEmployerRate,
                pensionMinMonthlyBase,
                pensionMaxMonthlyBase,
                healthEmployeeRate,
                healthEmployerRate,
                longTermCareRateOfHealth,
                employmentEmployeeRate,
                newEmployerRate);
    }

    private static void validateRate(BigDecimal rate, String name) {
        Objects.requireNonNull(rate, name + " must not be null");
        if (rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException(name + " must be in [0, 1]: " + rate);
        }
    }
}
