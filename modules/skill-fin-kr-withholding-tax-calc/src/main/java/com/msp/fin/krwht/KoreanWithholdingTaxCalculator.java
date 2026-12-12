package com.msp.fin.krwht;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Pure Java 21 Korean withholding tax (원천징수세액) calculator.
 * <p>
 * Supports:
 * <ul>
 *   <li>3.3% Business Income (사업소득: 3% 소득세 + 0.3% 지방소득세)</li>
 *   <li>8.8% Other Income (기타소득: 필요경비 60% 공제 후 20% 소득세 + 2% 지방소득세)</li>
 *   <li>15.4% Interest / Dividend Income (이자·배당소득: 14% 소득세 + 1.4% 지방소득세)</li>
 *   <li>10-won truncation ({@code 원단위 절사}) applied separately to national and local income tax</li>
 *   <li>Optional small-amount exemption ({@code 기타소득 과세최저한 50,000원 이하 소액부징수})</li>
 * </ul>
 */
public final class KoreanWithholdingTaxCalculator {

    /** 기타소득 과세최저한 (소득금액 50,000원 이하 비과세, 필요경비 60% 기준 지급액 125,000원 이하). */
    public static final long OTHER_INCOME_EXEMPTION_TAXABLE_THRESHOLD = 50_000L;

    private static final BigDecimal TEN = BigDecimal.TEN;

    private KoreanWithholdingTaxCalculator() {
    }

    /**
     * Truncates a KRW amount down to the nearest 10-won unit (원단위 절사).
     * Example: 3,709 -> 3,700; 9 -> 0.
     */
    public static long truncateTo10Won(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount must not be negative: " + amount);
        }
        return (amount / 10L) * 10L;
    }

    /**
     * Truncates a {@link BigDecimal} KRW amount down to the nearest 10-won unit (원단위 절사).
     */
    public static long truncateTo10Won(BigDecimal amount) {
        Objects.requireNonNull(amount, "amount must not be null");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("amount must not be negative: " + amount);
        }
        return amount.divide(TEN, 0, RoundingMode.DOWN).longValueExact() * 10L;
    }

    public static WithholdingTaxResult calculateBusinessIncome(long grossAmount) {
        return calculate(grossAmount, WithholdingTaxType.BUSINESS_INCOME_3_3, false);
    }

    public static WithholdingTaxResult calculateOtherIncome(long grossAmount) {
        return calculate(grossAmount, WithholdingTaxType.OTHER_INCOME_8_8, false);
    }

    public static WithholdingTaxResult calculateOtherIncome(long grossAmount, boolean applySmallAmountExemption) {
        return calculate(grossAmount, WithholdingTaxType.OTHER_INCOME_8_8, applySmallAmountExemption);
    }

    public static WithholdingTaxResult calculateInterestOrDividend(long grossAmount) {
        return calculate(grossAmount, WithholdingTaxType.INTEREST_DIVIDEND_15_4, false);
    }

    public static WithholdingTaxResult calculate(long grossAmount, WithholdingTaxType type) {
        return calculate(grossAmount, type, false);
    }

    public static WithholdingTaxResult calculate(
            long grossAmount, WithholdingTaxType type, boolean applySmallAmountExemption) {
        Objects.requireNonNull(type, "type must not be null");
        if (type == WithholdingTaxType.CUSTOM) {
            throw new IllegalArgumentException("Use calculateCustom(...) for WithholdingTaxType.CUSTOM");
        }
        validateGrossAmount(grossAmount);

        BigDecimal gross = BigDecimal.valueOf(grossAmount);
        long necessaryExpense = gross.multiply(type.necessaryExpenseRate())
                .setScale(0, RoundingMode.DOWN)
                .longValueExact();
        long taxableBase = grossAmount - necessaryExpense;

        if (applySmallAmountExemption
                && type == WithholdingTaxType.OTHER_INCOME_8_8
                && taxableBase <= OTHER_INCOME_EXEMPTION_TAXABLE_THRESHOLD) {
            return new WithholdingTaxResult(
                    type, grossAmount, necessaryExpense, taxableBase, 0L, 0L, 0L, grossAmount, true);
        }

        long nationalTax = truncateTo10Won(
                BigDecimal.valueOf(taxableBase).multiply(type.nationalIncomeTaxRate()));
        long localTax = truncateTo10Won(
                BigDecimal.valueOf(nationalTax).multiply(type.localTaxRatio()));
        long totalTax = nationalTax + localTax;
        long netPay = grossAmount - totalTax;

        return new WithholdingTaxResult(
                type, grossAmount, necessaryExpense, taxableBase, nationalTax, localTax, totalTax, netPay, false);
    }

    public static WithholdingTaxResult calculateCustom(
            long grossAmount,
            BigDecimal necessaryExpenseRate,
            BigDecimal nationalIncomeTaxRate,
            BigDecimal localTaxRatio) {
        validateGrossAmount(grossAmount);
        validateRate(necessaryExpenseRate, "necessaryExpenseRate");
        validateRate(nationalIncomeTaxRate, "nationalIncomeTaxRate");
        validateRate(localTaxRatio, "localTaxRatio");

        BigDecimal gross = BigDecimal.valueOf(grossAmount);
        long necessaryExpense = gross.multiply(necessaryExpenseRate)
                .setScale(0, RoundingMode.DOWN)
                .longValueExact();
        long taxableBase = grossAmount - necessaryExpense;

        long nationalTax = truncateTo10Won(
                BigDecimal.valueOf(taxableBase).multiply(nationalIncomeTaxRate));
        long localTax = truncateTo10Won(
                BigDecimal.valueOf(nationalTax).multiply(localTaxRatio));
        long totalTax = nationalTax + localTax;
        long netPay = grossAmount - totalTax;

        return new WithholdingTaxResult(
                WithholdingTaxType.CUSTOM,
                grossAmount,
                necessaryExpense,
                taxableBase,
                nationalTax,
                localTax,
                totalTax,
                netPay,
                false);
    }

    private static void validateGrossAmount(long grossAmount) {
        if (grossAmount < 0) {
            throw new IllegalArgumentException("grossAmount must not be negative: " + grossAmount);
        }
    }

    private static void validateRate(BigDecimal rate, String name) {
        Objects.requireNonNull(rate, name + " must not be null");
        if (rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException(name + " must be in [0, 1]: " + rate);
        }
    }
}
