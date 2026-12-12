package com.msp.fin.fxtriang;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure Java 21 FX rate table and pivot-currency triangulation converter.
 * Supports direct quotes, inverse rate resolution, pivot triangulation (e.g., KRW -> USD -> EUR),
 * configurable bid/ask spread (bps), and high-precision {@link BigDecimal} conversion.
 */
public final class FxTriangulationConverter {

    private static final int INTERMEDIATE_SCALE = 12;

    private final String pivotCurrency;
    private final Map<String, FxQuote> quotes = new ConcurrentHashMap<>();

    public FxTriangulationConverter() {
        this("USD");
    }

    public FxTriangulationConverter(String pivotCurrency) {
        this.pivotCurrency = FxQuote.normalizeCurrency(pivotCurrency, "pivotCurrency");
    }

    public String pivotCurrency() {
        return pivotCurrency;
    }

    public FxTriangulationConverter registerQuote(FxQuote quote) {
        Objects.requireNonNull(quote, "quote must not be null");
        quotes.put(pairKey(quote.baseCurrency(), quote.quoteCurrency()), quote);
        return this;
    }

    public FxTriangulationConverter registerRate(String baseCurrency, String quoteCurrency, BigDecimal midRate) {
        return registerQuote(FxQuote.of(baseCurrency, quoteCurrency, midRate, 0));
    }

    public FxTriangulationConverter registerRate(
            String baseCurrency, String quoteCurrency, BigDecimal midRate, int spreadBps) {
        return registerQuote(FxQuote.of(baseCurrency, quoteCurrency, midRate, spreadBps));
    }

    public BigDecimal getRate(String fromCurrency, String toCurrency) {
        return getRate(fromCurrency, toCurrency, FxSide.MID);
    }

    public BigDecimal getRate(String fromCurrency, String toCurrency, FxSide side) {
        return resolveRate(fromCurrency, toCurrency, side).rate();
    }

    public FxConversionResult convert(
            BigDecimal amount, String fromCurrency, String toCurrency, int targetScale) {
        return convert(amount, fromCurrency, toCurrency, targetScale, RoundingMode.HALF_UP, FxSide.MID);
    }

    public FxConversionResult convert(
            BigDecimal amount, String fromCurrency, String toCurrency, int targetScale, FxSide side) {
        return convert(amount, fromCurrency, toCurrency, targetScale, RoundingMode.HALF_UP, side);
    }

    public FxConversionResult convert(
            BigDecimal amount,
            String fromCurrency,
            String toCurrency,
            int targetScale,
            RoundingMode roundingMode,
            FxSide side) {
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        Objects.requireNonNull(side, "side must not be null");
        if (targetScale < 0) {
            throw new IllegalArgumentException("targetScale must be >= 0: " + targetScale);
        }

        String from = FxQuote.normalizeCurrency(fromCurrency, "fromCurrency");
        String to = FxQuote.normalizeCurrency(toCurrency, "toCurrency");

        ResolvedRate resolved = resolveRate(from, to, side);
        BigDecimal converted = amount.multiply(resolved.rate()).setScale(targetScale, roundingMode);

        return new FxConversionResult(
                from,
                to,
                amount,
                converted,
                resolved.rate(),
                resolved.route(),
                side);
    }

    private ResolvedRate resolveRate(String fromCurrency, String toCurrency, FxSide side) {
        Objects.requireNonNull(side, "side must not be null");
        String from = FxQuote.normalizeCurrency(fromCurrency, "fromCurrency");
        String to = FxQuote.normalizeCurrency(toCurrency, "toCurrency");

        if (from.equals(to)) {
            return new ResolvedRate(BigDecimal.ONE, List.of(from));
        }

        Optional<BigDecimal> directOrInverse = resolveDirectOrInverse(from, to, side);
        if (directOrInverse.isPresent()) {
            return new ResolvedRate(directOrInverse.get(), List.of(from, to));
        }

        if (!from.equals(pivotCurrency) && !to.equals(pivotCurrency)) {
            Optional<BigDecimal> leg1 = resolveDirectOrInverse(from, pivotCurrency, side);
            Optional<BigDecimal> leg2 = resolveDirectOrInverse(pivotCurrency, to, side);
            if (leg1.isPresent() && leg2.isPresent()) {
                BigDecimal triangulated = leg1.get()
                        .multiply(leg2.get())
                        .setScale(INTERMEDIATE_SCALE, RoundingMode.HALF_UP);
                return new ResolvedRate(triangulated, List.of(from, pivotCurrency, to));
            }
        }

        throw new IllegalArgumentException(
                "No FX rate or pivot (" + pivotCurrency + ") triangulation path from " + from + " to " + to);
    }

    private Optional<BigDecimal> resolveDirectOrInverse(String from, String to, FxSide side) {
        FxQuote direct = quotes.get(pairKey(from, to));
        if (direct != null) {
            return Optional.of(direct.rateFor(side));
        }

        FxQuote inverse = quotes.get(pairKey(to, from));
        if (inverse != null) {
            FxSide inverseSide = switch (side) {
                case MID -> FxSide.MID;
                case BID -> FxSide.ASK;
                case ASK -> FxSide.BID;
            };
            BigDecimal invertedRate = BigDecimal.ONE.divide(
                    inverse.rateFor(inverseSide), INTERMEDIATE_SCALE, RoundingMode.HALF_UP);
            return Optional.of(invertedRate);
        }

        return Optional.empty();
    }

    private static String pairKey(String base, String quote) {
        return base + "/" + quote;
    }

    private record ResolvedRate(BigDecimal rate, List<String> route) {
    }
}
