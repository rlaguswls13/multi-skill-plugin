package com.msp.fin.fxtriang;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FxTriangulationConverterTest {

    @Test
    void convertsDirectAndInverseCurrencyPairs() {
        FxTriangulationConverter fx = new FxTriangulationConverter();
        fx.registerRate("USD", "KRW", new BigDecimal("1400.00"));

        FxConversionResult direct = fx.convert(new BigDecimal("100.00"), "USD", "KRW", 0);
        assertEquals(new BigDecimal("140000"), direct.convertedAmount());
        assertEquals(List.of("USD", "KRW"), direct.route());
        assertFalse(direct.isTriangulated());

        FxConversionResult inverse = fx.convert(new BigDecimal("140000"), "KRW", "USD", 2);
        assertEquals(new BigDecimal("100.00"), inverse.convertedAmount());
        assertEquals(List.of("KRW", "USD"), inverse.route());
        assertFalse(inverse.isTriangulated());
    }

    @Test
    void triangulatesCrossCurrencyViaUsdPivot() {
        FxTriangulationConverter fx = new FxTriangulationConverter("USD");
        fx.registerRate("USD", "KRW", new BigDecimal("1400.00"));
        fx.registerRate("USD", "EUR", new BigDecimal("0.92"));

        // 1,400,000 KRW -> 1,000 USD -> 920.00 EUR
        FxConversionResult result = fx.convert(new BigDecimal("1400000"), "KRW", "EUR", 2);
        assertEquals(new BigDecimal("920.00"), result.convertedAmount());
        assertEquals(List.of("KRW", "USD", "EUR"), result.route());
        assertTrue(result.isTriangulated());
    }

    @Test
    void appliesBidAndAskSpreadBpsCorrectlyOnDirectAndInverse() {
        FxTriangulationConverter fx = new FxTriangulationConverter("USD");
        // 100 bps total spread => -0.5% bid (995.0), +0.5% ask (1005.0)
        fx.registerRate("USD", "KRW", new BigDecimal("1000"), 100);

        FxConversionResult mid = fx.convert(new BigDecimal("100"), "USD", "KRW", 0, FxSide.MID);
        FxConversionResult bid = fx.convert(new BigDecimal("100"), "USD", "KRW", 0, FxSide.BID);
        FxConversionResult ask = fx.convert(new BigDecimal("100"), "USD", "KRW", 0, FxSide.ASK);

        assertEquals(new BigDecimal("100000"), mid.convertedAmount());
        assertEquals(new BigDecimal("99500"), bid.convertedAmount());
        assertEquals(new BigDecimal("100500"), ask.convertedAmount());

        // Inverse BID uses 1 / direct ASK (< 1/mid), inverse ASK uses 1 / direct BID (> 1/mid)
        BigDecimal invBid = fx.getRate("KRW", "USD", FxSide.BID);
        BigDecimal invMid = fx.getRate("KRW", "USD", FxSide.MID);
        BigDecimal invAsk = fx.getRate("KRW", "USD", FxSide.ASK);
        assertTrue(invBid.compareTo(invMid) < 0);
        assertTrue(invAsk.compareTo(invMid) > 0);
    }

    @Test
    void handlesIdentityConversionAndCustomRoundingMode() {
        FxTriangulationConverter fx = new FxTriangulationConverter();
        FxConversionResult same = fx.convert(new BigDecimal("123.456"), "USD", "usd", 2, RoundingMode.DOWN, FxSide.MID);

        assertEquals(new BigDecimal("123.45"), same.convertedAmount());
        assertEquals(0, BigDecimal.ONE.compareTo(same.effectiveRate()));
        assertEquals(List.of("USD"), same.route());
        assertFalse(same.isTriangulated());
    }

    @Test
    void supportsCustomPivotCurrencyTriangulation() {
        FxTriangulationConverter fx = new FxTriangulationConverter("EUR");
        fx.registerRate("EUR", "GBP", new BigDecimal("0.85"));
        fx.registerRate("EUR", "CHF", new BigDecimal("0.95"));

        // 85 GBP -> 100 EUR -> 95 CHF
        FxConversionResult result = fx.convert(new BigDecimal("85.00"), "GBP", "CHF", 2);
        assertEquals(new BigDecimal("95.00"), result.convertedAmount());
        assertEquals(List.of("GBP", "EUR", "CHF"), result.route());
    }

    @Test
    void rejectsMissingPathAndInvalidQuoteParameters() {
        FxTriangulationConverter fx = new FxTriangulationConverter("USD");
        fx.registerRate("USD", "KRW", new BigDecimal("1400"));

        assertThrows(IllegalArgumentException.class,
                () -> fx.convert(new BigDecimal("100"), "KRW", "JPY", 0));
        assertThrows(IllegalArgumentException.class,
                () -> FxQuote.of("USD", "USD", BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,
                () -> FxQuote.of("USD", "KRW", BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> FxQuote.of("USD", "KRW", new BigDecimal("1400"), -1));
        assertThrows(IllegalArgumentException.class,
                () -> fx.convert(BigDecimal.TEN, "USD", "KRW", -1));
    }
}
