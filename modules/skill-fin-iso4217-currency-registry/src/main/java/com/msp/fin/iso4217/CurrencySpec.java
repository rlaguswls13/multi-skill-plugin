package com.msp.fin.iso4217;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Objects;

/**
 * Immutable specification for an ISO 4217 or custom currency.
 */
public record CurrencySpec(
        String alphaCode,
        int numericCode,
        int minorUnits,
        String symbol,
        String displayName,
        boolean custom) {

    public CurrencySpec {
        Objects.requireNonNull(alphaCode, "alphaCode must not be null");
        alphaCode = alphaCode.trim().toUpperCase(Locale.ROOT);
        if (!alphaCode.matches("[A-Z0-9]{2,10}")) {
            throw new IllegalArgumentException("alphaCode must be 2-10 uppercase alphanumeric characters: " + alphaCode);
        }
        if (numericCode < 0 || numericCode > 999) {
            throw new IllegalArgumentException("numericCode must be in [0, 999]: " + numericCode);
        }
        if (minorUnits < 0 || minorUnits > 8) {
            throw new IllegalArgumentException("minorUnits must be in [0, 8]: " + minorUnits);
        }
        Objects.requireNonNull(symbol, "symbol must not be null");
        symbol = symbol.trim();
        if (symbol.isEmpty()) {
            throw new IllegalArgumentException("symbol must not be blank");
        }
        Objects.requireNonNull(displayName, "displayName must not be null");
        displayName = displayName.trim();
        if (displayName.isEmpty()) {
            throw new IllegalArgumentException("displayName must not be blank");
        }
    }

    /**
     * Converts minor units (e.g., cents or won) to a major-unit {@link BigDecimal}
     * with exact scale equal to {@link #minorUnits()}.
     */
    public BigDecimal toMajor(long minorAmount) {
        return BigDecimal.valueOf(minorAmount, minorUnits);
    }

    /**
     * Converts a major-unit {@link BigDecimal} to minor units using {@link RoundingMode#HALF_UP}.
     */
    public long toMinor(BigDecimal majorAmount) {
        return toMinor(majorAmount, RoundingMode.HALF_UP);
    }

    /**
     * Converts a major-unit {@link BigDecimal} to minor units using the specified {@link RoundingMode}.
     */
    public long toMinor(BigDecimal majorAmount, RoundingMode roundingMode) {
        Objects.requireNonNull(majorAmount, "majorAmount must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        return majorAmount.movePointRight(minorUnits).setScale(0, roundingMode).longValueExact();
    }

    /**
     * Formats a minor-unit amount with currency symbol, grouping commas, and exact minor-unit decimals.
     * Example: USD 12345 -> "$123.45", KRW -12500 -> "-₩12,500".
     */
    public String formatMinor(long minorAmount) {
        return formatMajor(toMajor(minorAmount));
    }

    /**
     * Formats a major-unit {@link BigDecimal} with currency symbol, grouping commas,
     * and exact minor-unit decimals (rounded {@link RoundingMode#HALF_UP}).
     */
    public String formatMajor(BigDecimal majorAmount) {
        Objects.requireNonNull(majorAmount, "majorAmount must not be null");
        BigDecimal scaled = majorAmount.setScale(minorUnits, RoundingMode.HALF_UP);
        boolean negative = scaled.signum() < 0;
        BigDecimal abs = scaled.abs();

        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.US);
        StringBuilder pattern = new StringBuilder("#,##0");
        if (minorUnits > 0) {
            pattern.append('.');
            pattern.append("0".repeat(minorUnits));
        }
        DecimalFormat df = new DecimalFormat(pattern.toString(), symbols);
        df.setRoundingMode(RoundingMode.HALF_UP);

        String formattedNumber = df.format(abs);
        return (negative ? "-" : "") + symbol + formattedNumber;
    }

    /**
     * Returns the zero-padded 3-digit ISO numeric code (e.g., "036" for AUD, "410" for KRW).
     */
    public String numericCodePadded() {
        return String.format(Locale.ROOT, "%03d", numericCode);
    }
}
