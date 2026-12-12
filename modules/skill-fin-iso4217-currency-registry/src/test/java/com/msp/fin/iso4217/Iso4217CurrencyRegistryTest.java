package com.msp.fin.iso4217;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Iso4217CurrencyRegistryTest {

    @Test
    void supportsAllRequiredStandardIsoCurrencies() {
        Iso4217CurrencyRegistry registry = Iso4217CurrencyRegistry.createDefault();
        List<String> required = List.of(
                "KRW", "USD", "EUR", "JPY", "GBP", "CNY", "CHF",
                "AUD", "CAD", "SGD", "HKD", "VND", "THB", "TWD",
                "INR", "BRL", "MXN", "KWD", "BHD", "JOD");

        for (String code : required) {
            assertTrue(registry.isSupported(code), "Expected built-in currency: " + code);
        }

        CurrencySpec krw = registry.getByAlpha("krw");
        assertEquals("KRW", krw.alphaCode());
        assertEquals(410, krw.numericCode());
        assertEquals("410", krw.numericCodePadded());
        assertEquals(0, krw.minorUnits());
        assertEquals("₩", krw.symbol());
        assertFalse(krw.custom());

        CurrencySpec aud = registry.findByNumeric(36).orElseThrow();
        assertEquals("AUD", aud.alphaCode());
        assertEquals("036", aud.numericCodePadded());
    }

    @Test
    void formatsZeroTwoAndThreeMinorUnitCurrenciesAccurately() {
        Iso4217CurrencyRegistry registry = Iso4217CurrencyRegistry.createDefault();

        assertEquals("₩1,250,000", registry.formatMinor("KRW", 1_250_000L));
        assertEquals("-₩5,000", registry.formatMinor("KRW", -5_000L));
        assertEquals("$1,234.56", registry.formatMinor("USD", 123_456L));
        assertEquals("-$0.05", registry.formatMinor("USD", -5L));
        assertEquals("€0.00", registry.formatMinor("EUR", 0L));
        assertEquals("KD12.345", registry.formatMinor("KWD", 12_345L));
        assertEquals("¥98,765", registry.formatMinor("JPY", 98_765L));
    }

    @Test
    void convertsBetweenMinorAndMajorUnitsExactly() {
        Iso4217CurrencyRegistry registry = Iso4217CurrencyRegistry.createDefault();

        assertEquals(new BigDecimal("123.45"), registry.toMajor("USD", 12_345L));
        assertEquals(12_345L, registry.toMinor("USD", new BigDecimal("123.45")));
        assertEquals(12_346L, registry.toMinor("USD", new BigDecimal("123.455"), RoundingMode.HALF_UP));
        assertEquals(12_345L, registry.toMinor("USD", new BigDecimal("123.455"), RoundingMode.DOWN));

        assertEquals(new BigDecimal("50000"), registry.toMajor("KRW", 50_000L));
        assertEquals(50_000L, registry.toMinor("KRW", new BigDecimal("50000")));

        assertEquals(new BigDecimal("1.500"), registry.toMajor("KWD", 1_500L));
    }

    @Test
    void registersCustomCurrencySuchAsBtcAndFormatsSatoshis() {
        Iso4217CurrencyRegistry registry = Iso4217CurrencyRegistry.createDefault();
        CurrencySpec btc = registry.registerCustom("btc", 0, 8, "₿", "Bitcoin");

        assertEquals("BTC", btc.alphaCode());
        assertTrue(btc.custom());
        assertTrue(registry.isSupported("BTC"));
        assertEquals("₿1.25000000", registry.formatMinor("BTC", 125_000_000L));
        assertEquals(new BigDecimal("0.00050000"), registry.toMajor("BTC", 50_000L));
    }

    @Test
    void rejectsOverridingBuiltInIsoCurrencyOrInvalidInputs() {
        Iso4217CurrencyRegistry registry = Iso4217CurrencyRegistry.createDefault();

        assertThrows(IllegalArgumentException.class,
                () -> registry.registerCustom("USD", 0, 2, "$", "Fake Dollar"));
        assertThrows(IllegalArgumentException.class,
                () -> registry.registerCustom("XBT", 840, 2, "X", "Duplicate Numeric"));
        assertThrows(IllegalArgumentException.class,
                () -> registry.getByAlpha("ZZZ"));
        assertThrows(IllegalArgumentException.class,
                () -> new CurrencySpec("!", 0, 2, "$", "Bad", true));
        assertThrows(IllegalArgumentException.class,
                () -> new CurrencySpec("BTC", 0, 9, "₿", "Too many decimals", true));
    }

    @Test
    void handlesBlankLookupAndZeroNumericGracefully() {
        Iso4217CurrencyRegistry registry = Iso4217CurrencyRegistry.createDefault();

        assertTrue(registry.findByAlpha(null).isEmpty());
        assertTrue(registry.findByAlpha("   ").isEmpty());
        assertTrue(registry.findByNumeric(0).isEmpty());
        assertTrue(registry.findByNumeric(-1).isEmpty());
        assertFalse(registry.isSupported("UNKNOWN"));
    }
}
