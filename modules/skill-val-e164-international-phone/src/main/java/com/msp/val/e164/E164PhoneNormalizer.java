package com.msp.val.e164;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Validates and normalizes ITU-T E.164 international phone numbers ({@code +[1-9][0-9]{6,14}}),
 * extracting known country calling codes (e.g. +1, +44, +81, +82, +86).
 */
public final class E164PhoneNormalizer {

    public record ParsedPhone(String e164, String countryCallingCode, String nationalNumber) {}

    private static final Map<String, String> COUNTRY_CODES = new LinkedHashMap<>();
    static {
        COUNTRY_CODES.put("1", "US/CA");
        COUNTRY_CODES.put("44", "GB");
        COUNTRY_CODES.put("49", "DE");
        COUNTRY_CODES.put("33", "FR");
        COUNTRY_CODES.put("61", "AU");
        COUNTRY_CODES.put("65", "SG");
        COUNTRY_CODES.put("81", "JP");
        COUNTRY_CODES.put("82", "KR");
        COUNTRY_CODES.put("86", "CN");
        COUNTRY_CODES.put("91", "IN");
        COUNTRY_CODES.put("852", "HK");
        COUNTRY_CODES.put("886", "TW");
    }

    private E164PhoneNormalizer() {}

    public static String normalize(String raw, String defaultCountryCallingCode) {
        Objects.requireNonNull(raw, "raw");
        String stripped = raw.trim().replaceAll("[\\s\\-().]+", "");
        if (stripped.startsWith("00")) stripped = "+" + stripped.substring(2);
        if (!stripped.startsWith("+")) {
            if (defaultCountryCallingCode == null || defaultCountryCallingCode.isBlank()) {
                throw new IllegalArgumentException("Missing '+' prefix and no defaultCountryCallingCode");
            }
            String cc = defaultCountryCallingCode.replaceAll("\\D", "");
            if (stripped.startsWith("0")) stripped = stripped.substring(1);
            stripped = "+" + cc + stripped;
        }
        if (!isValidE164(stripped)) {
            throw new IllegalArgumentException("Invalid E.164 phone number: " + raw);
        }
        return stripped;
    }

    public static boolean isValidE164(String candidate) {
        return candidate != null && candidate.matches("^\\+[1-9]\\d{6,14}$");
    }

    public static Optional<ParsedPhone> parse(String e164) {
        if (!isValidE164(e164)) return Optional.empty();
        String digits = e164.substring(1);
        for (int len = 3; len >= 1; len--) {
            if (digits.length() > len) {
                String prefix = digits.substring(0, len);
                if (COUNTRY_CODES.containsKey(prefix)) {
                    return Optional.of(new ParsedPhone(e164, prefix, digits.substring(len)));
                }
            }
        }
        return Optional.of(new ParsedPhone(e164, "", digits));
    }
}
