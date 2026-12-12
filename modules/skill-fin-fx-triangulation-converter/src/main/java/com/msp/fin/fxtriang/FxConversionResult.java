package com.msp.fin.fxtriang;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Result of an FX conversion including the effective rate and currency hop route.
 */
public record FxConversionResult(
        String fromCurrency,
        String toCurrency,
        BigDecimal sourceAmount,
        BigDecimal convertedAmount,
        BigDecimal effectiveRate,
        List<String> route,
        FxSide side) {

    public FxConversionResult {
        Objects.requireNonNull(fromCurrency, "fromCurrency must not be null");
        Objects.requireNonNull(toCurrency, "toCurrency must not be null");
        Objects.requireNonNull(sourceAmount, "sourceAmount must not be null");
        Objects.requireNonNull(convertedAmount, "convertedAmount must not be null");
        Objects.requireNonNull(effectiveRate, "effectiveRate must not be null");
        Objects.requireNonNull(route, "route must not be null");
        Objects.requireNonNull(side, "side must not be null");
        route = List.copyOf(route);
    }

    public boolean isTriangulated() {
        return route.size() > 2;
    }
}
