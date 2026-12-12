package com.msp.fin.krsocialins;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Pure Java 21 Korean 4대보험 (National Pension, Health, Long-Term Care, Employment Insurance)
 * payroll deduction calculator with 10-won truncation ({@code 원단위 절사}) and configurable rates.
 */
public final class KoreanSocialInsuranceCalculator {

    private static final KoreanSocialInsuranceCalculator STANDARD_INSTANCE =
            new KoreanSocialInsuranceCalculator(SocialInsuranceRates.standard2025());

    private final SocialInsuranceRates rates;

    private KoreanSocialInsuranceCalculator(SocialInsuranceRates rates) {
        this.rates = Objects.requireNonNull(rates, "rates must not be null");
    }

    public static KoreanSocialInsuranceCalculator standard() {
        return STANDARD_INSTANCE;
    }

    public static KoreanSocialInsuranceCalculator withRates(SocialInsuranceRates rates) {
        return new KoreanSocialInsuranceCalculator(rates);
    }

    public SocialInsuranceRates rates() {
        return rates;
    }

    /**
     * Truncates a non-negative KRW amount down to the nearest 10-won unit (원단위 절사).
     */
    public static long truncateTo10Won(BigDecimal amount) {
        Objects.requireNonNull(amount, "amount must not be null");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("amount must not be negative: " + amount);
        }
        return amount.divide(BigDecimal.TEN, 0, RoundingMode.DOWN).longValueExact() * 10L;
    }

    /**
     * Calculates monthly 4대보험 employee deductions and employer contributions for a monthly taxable wage.
     */
    public SocialInsuranceDeduction calculate(long monthlyTaxableWage) {
        if (monthlyTaxableWage < 0) {
            throw new IllegalArgumentException("monthlyTaxableWage must not be negative: " + monthlyTaxableWage);
        }
        if (monthlyTaxableWage == 0L) {
            InsuranceShare zero = new InsuranceShare(0L, 0L);
            return new SocialInsuranceDeduction(0L, 0L, zero, zero, zero, zero, 0L, 0L, 0L, 0L);
        }

        long pensionBase = Math.max(
                rates.pensionMinMonthlyBase(),
                Math.min(monthlyTaxableWage, rates.pensionMaxMonthlyBase()));

        BigDecimal wageBd = BigDecimal.valueOf(monthlyTaxableWage);
        BigDecimal pensionBaseBd = BigDecimal.valueOf(pensionBase);

        InsuranceShare pension = new InsuranceShare(
                truncateTo10Won(pensionBaseBd.multiply(rates.pensionEmployeeRate())),
                truncateTo10Won(pensionBaseBd.multiply(rates.pensionEmployerRate()))
        );

        long healthEmp = truncateTo10Won(wageBd.multiply(rates.healthEmployeeRate()));
        long healthEmpr = truncateTo10Won(wageBd.multiply(rates.healthEmployerRate()));
        InsuranceShare health = new InsuranceShare(healthEmp, healthEmpr);

        InsuranceShare ltc = new InsuranceShare(
                truncateTo10Won(BigDecimal.valueOf(healthEmp).multiply(rates.longTermCareRateOfHealth())),
                truncateTo10Won(BigDecimal.valueOf(healthEmpr).multiply(rates.longTermCareRateOfHealth()))
        );

        InsuranceShare employment = new InsuranceShare(
                truncateTo10Won(wageBd.multiply(rates.employmentEmployeeRate())),
                truncateTo10Won(wageBd.multiply(rates.employmentEmployerRate()))
        );

        long totalEmployee = pension.employee() + health.employee() + ltc.employee() + employment.employee();
        long totalEmployer = pension.employer() + health.employer() + ltc.employer() + employment.employer();

        return new SocialInsuranceDeduction(
                monthlyTaxableWage,
                pensionBase,
                pension,
                health,
                ltc,
                employment,
                totalEmployee,
                totalEmployer,
                totalEmployee + totalEmployer,
                monthlyTaxableWage - totalEmployee
        );
    }
}
