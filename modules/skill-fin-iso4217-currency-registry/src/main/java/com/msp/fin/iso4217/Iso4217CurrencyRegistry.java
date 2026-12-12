package com.msp.fin.iso4217;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure Java 21 ISO 4217 currency registry supporting standard currencies (0/2/3 minor units),
 * numeric code lookups, custom currency registration (e.g., BTC), and minor/major formatting.
 */
public final class Iso4217CurrencyRegistry {

    private static final Map<String, CurrencySpec> BUILT_IN_BY_ALPHA;
    private static final Map<Integer, CurrencySpec> BUILT_IN_BY_NUMERIC;

    static {
        Map<String, CurrencySpec> byAlpha = new ConcurrentHashMap<>();
        Map<Integer, CurrencySpec> byNumeric = new ConcurrentHashMap<>();

        CurrencySpec[] standards = {
                // 0 minor units
                iso("KRW", 410, 0, "₩", "South Korean Won"),
                iso("JPY", 392, 0, "¥", "Japanese Yen"),
                iso("VND", 704, 0, "₫", "Vietnamese Dong"),
                // 2 minor units
                iso("USD", 840, 2, "$", "US Dollar"),
                iso("EUR", 978, 2, "€", "Euro"),
                iso("GBP", 826, 2, "£", "Pound Sterling"),
                iso("CNY", 156, 2, "¥", "Chinese Yuan"),
                iso("CHF", 756, 2, "CHF", "Swiss Franc"),
                iso("AUD", 36, 2, "A$", "Australian Dollar"),
                iso("CAD", 124, 2, "C$", "Canadian Dollar"),
                iso("SGD", 702, 2, "S$", "Singapore Dollar"),
                iso("HKD", 344, 2, "HK$", "Hong Kong Dollar"),
                iso("THB", 764, 2, "฿", "Thai Baht"),
                iso("TWD", 901, 2, "NT$", "New Taiwan Dollar"),
                iso("INR", 356, 2, "₹", "Indian Rupee"),
                iso("BRL", 986, 2, "R$", "Brazilian Real"),
                iso("MXN", 484, 2, "MX$", "Mexican Peso"),
                // 3 minor units
                iso("KWD", 414, 3, "KD", "Kuwaiti Dinar"),
                iso("BHD", 48, 3, "BD", "Bahraini Dinar"),
                iso("JOD", 400, 3, "JD", "Jordanian Dinar")
        };

        for (CurrencySpec spec : standards) {
            byAlpha.put(spec.alphaCode(), spec);
            byNumeric.put(spec.numericCode(), spec);
        }
        BUILT_IN_BY_ALPHA = Collections.unmodifiableMap(byAlpha);
        BUILT_IN_BY_NUMERIC = Collections.unmodifiableMap(byNumeric);
    }

    private final Map<String, CurrencySpec> byAlpha = new ConcurrentHashMap<>();
    private final Map<Integer, CurrencySpec> byNumeric = new ConcurrentHashMap<>();

    private Iso4217CurrencyRegistry() {
        byAlpha.putAll(BUILT_IN_BY_ALPHA);
        byNumeric.putAll(BUILT_IN_BY_NUMERIC);
    }

    private static CurrencySpec iso(String alpha, int numeric, int minorUnits, String symbol, String name) {
        return new CurrencySpec(alpha, numeric, minorUnits, symbol, name, false);
    }

    /**
     * Creates a new registry pre-populated with all built-in ISO 4217 currencies.
     */
    public static Iso4217CurrencyRegistry createDefault() {
        return new Iso4217CurrencyRegistry();
    }

    /**
     * Registers a custom currency (e.g., BTC, ETH, POINTS). Built-in ISO codes cannot be overwritten.
     */
    public CurrencySpec registerCustom(
            String alphaCode, int numericCode, int minorUnits, String symbol, String displayName) {
        CurrencySpec spec = new CurrencySpec(alphaCode, numericCode, minorUnits, symbol, displayName, true);
        if (BUILT_IN_BY_ALPHA.containsKey(spec.alphaCode())) {
            throw new IllegalArgumentException("Cannot override built-in ISO 4217 currency: " + spec.alphaCode());
        }
        if (numericCode > 0 && BUILT_IN_BY_NUMERIC.containsKey(numericCode)) {
            throw new IllegalArgumentException("Cannot reuse built-in ISO numeric code: " + numericCode);
        }
        byAlpha.put(spec.alphaCode(), spec);
        if (numericCode > 0) {
            byNumeric.put(numericCode, spec);
        }
        return spec;
    }

    public Optional<CurrencySpec> findByAlpha(String alphaCode) {
        if (alphaCode == null || alphaCode.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byAlpha.get(alphaCode.trim().toUpperCase(Locale.ROOT)));
    }

    public CurrencySpec getByAlpha(String alphaCode) {
        return findByAlpha(alphaCode)
                .orElseThrow(() -> new IllegalArgumentException("Unsupported currency alpha code: " + alphaCode));
    }

    public Optional<CurrencySpec> findByNumeric(int numericCode) {
        if (numericCode <= 0) {
            return Optional.empty();
        }
        return Optional.ofNullable(byNumeric.get(numericCode));
    }

    public boolean isSupported(String alphaCode) {
        return findByAlpha(alphaCode).isPresent();
    }

    public Collection<CurrencySpec> allCurrencies() {
        return Collections.unmodifiableCollection(byAlpha.values());
    }

    public String formatMinor(String alphaCode, long minorAmount) {
        return getByAlpha(alphaCode).formatMinor(minorAmount);
    }

    public String formatMajor(String alphaCode, BigDecimal majorAmount) {
        return getByAlpha(alphaCode).formatMajor(majorAmount);
    }

    public BigDecimal toMajor(String alphaCode, long minorAmount) {
        return getByAlpha(alphaCode).toMajor(minorAmount);
    }

    public long toMinor(String alphaCode, BigDecimal majorAmount) {
        return getByAlpha(alphaCode).toMinor(majorAmount);
    }

    public long toMinor(String alphaCode, BigDecimal majorAmount, RoundingMode roundingMode) {
        Objects.requireNonNull(roundingMode, "roundingMode must not be null");
        return getByAlpha(alphaCode).toMinor(majorAmount, roundingMode);
    }
}
