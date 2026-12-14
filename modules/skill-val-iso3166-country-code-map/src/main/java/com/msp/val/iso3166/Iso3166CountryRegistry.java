package com.msp.val.iso3166;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Pure Java 21 ISO 3166-1 country code validator and Alpha-2 <-> Alpha-3 converter backed
 * by the JVM's built-in {@link Locale#getISOCountries()} registry.
 */
public final class Iso3166CountryRegistry {

    public record CountryInfo(String alpha2, String alpha3, String englishName) {}

    private static final Map<String, CountryInfo> BY_ALPHA2 = new HashMap<>();
    private static final Map<String, CountryInfo> BY_ALPHA3 = new HashMap<>();

    static {
        for (String a2 : Locale.getISOCountries()) {
            Locale loc = Locale.of("", a2);
            try {
                String a3 = loc.getISO3Country();
                CountryInfo info = new CountryInfo(a2, a3, loc.getDisplayCountry(Locale.ENGLISH));
                BY_ALPHA2.put(a2, info);
                BY_ALPHA3.put(a3, info);
            } catch (RuntimeException ignored) {
                // Skip rare codes without ISO3 mapping
            }
        }
    }

    private Iso3166CountryRegistry() {}

    public static Optional<CountryInfo> lookup(String code) {
        if (code == null || code.isBlank()) return Optional.empty();
        String norm = code.trim().toUpperCase(Locale.ROOT);
        if (norm.length() == 2) return Optional.ofNullable(BY_ALPHA2.get(norm));
        if (norm.length() == 3) return Optional.ofNullable(BY_ALPHA3.get(norm));
        return Optional.empty();
    }

    public static boolean isValid(String code) {
        return lookup(code).isPresent();
    }

    public static Optional<String> toAlpha3(String alpha2) {
        return lookup(alpha2).map(CountryInfo::alpha3);
    }

    public static Optional<String> toAlpha2(String alpha3) {
        return lookup(alpha3).map(CountryInfo::alpha2);
    }
}
