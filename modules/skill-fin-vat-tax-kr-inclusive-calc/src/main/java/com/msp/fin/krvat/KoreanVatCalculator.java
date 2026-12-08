package com.msp.fin.krvat;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Korean Value-Added Tax (부가가치세, default 10%) forward (tax-exclusive) and
 * reverse (tax-inclusive) calculator in integer KRW minor units.
 */
public final class KoreanVatCalculator {

    /** Statutory Korean VAT rate (10%). */
    public static final BigDecimal DEFAULT_KR_VAT_RATE = new BigDecimal("0.10");

    private KoreanVatCalculator() {
    }

    /**
     * Reverse-calculates supply price and VAT from a tax-inclusive total amount using 10% VAT and HALF_UP rounding.
     */
    public static VatBreakdown fromTaxInclusive(long totalAmount) {
        return fromTaxInclusive(totalAmount, DEFAULT_KR_VAT_RATE, KrVatRoundingMode.HALF_UP);
    }

    /**
     * Reverse-calculates supply price and VAT from a tax-inclusive total amount using 10% VAT and the given rounding mode.
     */
    public static VatBreakdown fromTaxInclusive(long totalAmount, KrVatRoundingMode roundingMode) {
        return fromTaxInclusive(totalAmount, DEFAULT_KR_VAT_RATE, roundingMode);
    }

    /**
     * Reverse-calculates supply price and VAT from a tax-inclusive total amount using a custom VAT rate and rounding mode.
     * Computes {@code supplyPrice = round(totalAmount / (1 + vatRate))} and {@code vatAmount = totalAmount - supplyPrice}.
     */
    public static VatBreakdown fromTaxInclusive(long totalAmount, BigDecimal vatRate, KrVatRoundingMode roundingMode) {
        validateAmountAndRate(totalAmount, vatRate, roundingMode);
        if (totalAmount == 0 || vatRate.compareTo(BigDecimal.ZERO) == 0) {
            return new VatBreakdown(totalAmount, 0L, totalAmount, vatRate, roundingMode);
        }
        BigDecimal divisor = BigDecimal.ONE.add(vatRate);
        long supplyPrice = BigDecimal.valueOf(totalAmount)
                .divide(divisor, 0, roundingMode.toJavaRoundingMode())
                .longValueExact();
        long vatAmount = totalAmount - supplyPrice;
        return new VatBreakdown(supplyPrice, vatAmount, totalAmount, vatRate, roundingMode);
    }

    /**
     * Forward-calculates VAT and total amount from a tax-exclusive supply price using 10% VAT and HALF_UP rounding.
     */
    public static VatBreakdown fromTaxExclusive(long supplyPrice) {
        return fromTaxExclusive(supplyPrice, DEFAULT_KR_VAT_RATE, KrVatRoundingMode.HALF_UP);
    }

    /**
     * Forward-calculates VAT and total amount from a tax-exclusive supply price using 10% VAT and the given rounding mode.
     */
    public static VatBreakdown fromTaxExclusive(long supplyPrice, KrVatRoundingMode roundingMode) {
        return fromTaxExclusive(supplyPrice, DEFAULT_KR_VAT_RATE, roundingMode);
    }

    /**
     * Forward-calculates VAT and total amount from a tax-exclusive supply price using a custom VAT rate and rounding mode.
     * Computes {@code vatAmount = round(supplyPrice * vatRate)} and {@code totalAmount = supplyPrice + vatAmount}.
     */
    public static VatBreakdown fromTaxExclusive(long supplyPrice, BigDecimal vatRate, KrVatRoundingMode roundingMode) {
        validateAmountAndRate(supplyPrice, vatRate, roundingMode);
        if (supplyPrice == 0 || vatRate.compareTo(BigDecimal.ZERO) == 0) {
            return new VatBreakdown(supplyPrice, 0L, supplyPrice, vatRate, roundingMode);
        }
        long vatAmount = BigDecimal.valueOf(supplyPrice)
                .multiply(vatRate)
                .setScale(0, roundingMode.toJavaRoundingMode())
                .longValueExact();
        long totalAmount = Math.addExact(supplyPrice, vatAmount);
        return new VatBreakdown(supplyPrice, vatAmount, totalAmount, vatRate, roundingMode);
    }

    /**
     * Produces a tax-exempt (면세) breakdown where {@code vatAmount == 0}.
     */
    public static VatBreakdown taxExempt(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount must be non-negative: " + amount);
        }
        return new VatBreakdown(amount, 0L, amount, BigDecimal.ZERO, KrVatRoundingMode.FLOOR);
    }

    private static void validateAmountAndRate(long amount, BigDecimal vatRate, KrVatRoundingMode roundingMode) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount must be non-negative: " + amount);
        }
        Objects.requireNonNull(vatRate, "vatRate must not be null");
        if (vatRate.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("VAT rate must be non-negative: " + vatRate);
        }
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
    }
}
