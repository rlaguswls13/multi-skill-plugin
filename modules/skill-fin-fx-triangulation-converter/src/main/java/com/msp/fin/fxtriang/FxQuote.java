package com.msp.fin.fxtriang;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Objects;

/**
 * Immutable FX quote representing {@code 1 baseCurrency = midRate quoteCurrency}
 * with an optional total bid/ask spread in basis points (1 bps = 0.01%).
 */
public record FxQuote(
        String baseCurrency,
        String quoteCurrency,
        BigDecimal midRate,
        int spreadBps) {

    private static final BigDecimal TWO_HUNDRED_PERCENT_BPS = new BigDecimal("20000");
    private static final int SPREAD_CALC_SCALE = 12;

    public FxQuote {
        baseCurrency = normalizeCurrency(baseCurrency, "baseCurrency");
        quoteCurrency = normalizeCurrency(quoteCurrency, "quoteCurrency");
        if (baseCurrency.equals(quoteCurrency)) {
            throw new IllegalArgumentException("baseCurrency and quoteCurrency must differ: " + baseCurrency);
        }
        Objects.requireNonNull(midRate, "midRate must not be null");
        if (midRate.signum() <= 0) {
            throw new IllegalArgumentException("midRate must be strictly positive: " + midRate);
        }
        if (spreadBps < 0 || spreadBps >= 20_000) {
            throw new IllegalArgumentException("spreadBps must be in [0, 19999]: " + spreadBps);
        }
    }

    public static FxQuote of(String baseCurrency, String quoteCurrency, BigDecimal midRate) {
        return new FxQuote(baseCurrency, quoteCurrency, midRate, 0);
    }

    public static FxQuote of(String baseCurrency, String quoteCurrency, BigDecimal midRate, int spreadBps) {
        return new FxQuote(baseCurrency, quoteCurrency, midRate, spreadBps);
    }

    public BigDecimal bidRate() {
        if (spreadBps == 0) {
            return midRate;
        }
        BigDecimal halfSpread = BigDecimal.valueOf(spreadBps)
                .divide(TWO_HUNDRED_PERCENT_BPS, SPREAD_CALC_SCALE, RoundingMode.HALF_UP);
        return midRate.multiply(BigDecimal.ONE.subtract(halfSpread));
    }

    public BigDecimal askRate() {
        if (spreadBps == 0) {
            return midRate;
        }
        BigDecimal halfSpread = BigDecimal.valueOf(spreadBps)
                .divide(TWO_HUNDRED_PERCENT_BPS, SPREAD_CALC_SCALE, RoundingMode.HALF_UP);
        return midRate.multiply(BigDecimal.ONE.add(halfSpread));
    }

    public BigDecimal rateFor(FxSide side) {
        Objects.requireNonNull(side, "side must not be null");
        return switch (side) {
            case MID -> midRate;
            case BID -> bidRate();
            case ASK -> askRate();
        };
    }

    static String normalizeCurrency(String code, String fieldName) {
        Objects.requireNonNull(code, fieldName + " must not be null");
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("[A-Z0-9]{2,10}")) {
            throw new IllegalArgumentException(fieldName + " must be 2-10 uppercase alphanumeric characters: " + code);
        }
        return normalized;
    }
}
