package com.msp.fin.iban;

import java.math.BigInteger;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * ISO 13616 IBAN validator supporting country-specific length verification,
 * ISO 7064 Mod 97-10 checksum verification via {@link BigInteger}, and
 * electronic/print formatting.
 */
public final class IbanValidator {

    private static final Pattern BASIC_IBAN_PATTERN = Pattern.compile("^[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}$");
    private static final BigInteger NINETY_SEVEN = BigInteger.valueOf(97);

    /** ISO 13616 official IBAN lengths by ISO 3166-1 alpha-2 country code. */
    private static final Map<String, Integer> COUNTRY_LENGTHS = Map.ofEntries(
            Map.entry("AD", 24), Map.entry("AE", 23), Map.entry("AL", 28), Map.entry("AT", 20),
            Map.entry("AZ", 28), Map.entry("BA", 20), Map.entry("BE", 16), Map.entry("BG", 22),
            Map.entry("BH", 22), Map.entry("BR", 29), Map.entry("BY", 28), Map.entry("CH", 21),
            Map.entry("CR", 22), Map.entry("CY", 28), Map.entry("CZ", 24), Map.entry("DE", 22),
            Map.entry("DK", 18), Map.entry("DO", 28), Map.entry("EE", 20), Map.entry("EG", 29),
            Map.entry("ES", 24), Map.entry("FI", 18), Map.entry("FO", 18), Map.entry("FR", 27),
            Map.entry("GB", 22), Map.entry("GE", 22), Map.entry("GI", 23), Map.entry("GL", 18),
            Map.entry("GR", 27), Map.entry("GT", 28), Map.entry("HR", 21), Map.entry("HU", 28),
            Map.entry("IE", 22), Map.entry("IL", 23), Map.entry("IQ", 23), Map.entry("IS", 26),
            Map.entry("IT", 27), Map.entry("JO", 30), Map.entry("KW", 30), Map.entry("KZ", 20),
            Map.entry("LB", 28), Map.entry("LC", 32), Map.entry("LI", 21), Map.entry("LT", 20),
            Map.entry("LU", 20), Map.entry("LV", 21), Map.entry("LY", 25), Map.entry("MC", 27),
            Map.entry("MD", 24), Map.entry("ME", 22), Map.entry("MK", 19), Map.entry("MR", 27),
            Map.entry("MT", 31), Map.entry("MU", 30), Map.entry("NL", 18), Map.entry("NO", 15),
            Map.entry("PK", 24), Map.entry("PL", 28), Map.entry("PS", 29), Map.entry("PT", 25),
            Map.entry("QA", 29), Map.entry("RO", 24), Map.entry("RS", 22), Map.entry("SA", 24),
            Map.entry("SC", 31), Map.entry("SE", 24), Map.entry("SI", 19), Map.entry("SK", 24),
            Map.entry("SM", 27), Map.entry("ST", 25), Map.entry("SV", 28), Map.entry("TL", 23),
            Map.entry("TN", 24), Map.entry("TR", 26), Map.entry("UA", 29), Map.entry("VA", 22),
            Map.entry("VG", 24), Map.entry("XK", 20)
    );

    private IbanValidator() {
    }

    /**
     * Strips whitespace and hyphens and uppercases the input.
     */
    public static String normalize(String iban) {
        if (iban == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(iban.length());
        for (int i = 0; i < iban.length(); i++) {
            char c = iban.charAt(i);
            if (!Character.isWhitespace(c) && c != '-') {
                sb.append(Character.toUpperCase(c));
            }
        }
        return sb.toString();
    }

    /**
     * Validates an IBAN according to ISO 13616 structure, country length, and MOD 97-10 checksum.
     */
    public static IbanValidationResult validate(String iban) {
        if (iban == null || iban.isBlank()) {
            return IbanValidationResult.invalid("", "IBAN must not be null or blank");
        }
        String normalized = normalize(iban);
        if (!BASIC_IBAN_PATTERN.matcher(normalized).matches()) {
            return IbanValidationResult.invalid(normalized, "IBAN fails basic alphanumeric/check-digit format");
        }
        String countryCode = normalized.substring(0, 2);
        Integer expectedLength = COUNTRY_LENGTHS.get(countryCode);
        if (expectedLength == null) {
            return IbanValidationResult.invalid(normalized, "Unsupported IBAN country code: " + countryCode);
        }
        if (normalized.length() != expectedLength) {
            return IbanValidationResult.invalid(normalized,
                    "Invalid length for country " + countryCode + ": expected "
                            + expectedLength + ", got " + normalized.length());
        }
        if (!passesMod97Check(normalized)) {
            return IbanValidationResult.invalid(normalized, "ISO 7064 MOD 97-10 checksum failed");
        }
        return IbanValidationResult.ok(normalized);
    }

    public static boolean isValid(String iban) {
        return validate(iban).valid();
    }

    /**
     * Validates and returns the compact electronic IBAN format (uppercase, no spaces).
     */
    public static String formatElectronic(String iban) {
        IbanValidationResult result = validate(iban);
        if (!result.valid()) {
            throw new IllegalArgumentException("Invalid IBAN: " + result.errorReason());
        }
        return result.normalizedIban();
    }

    /**
     * Validates and formats the IBAN into 4-character print groups separated by single spaces.
     */
    public static String formatPrint(String iban) {
        String electronic = formatElectronic(iban);
        StringBuilder sb = new StringBuilder(electronic.length() + electronic.length() / 4);
        for (int i = 0; i < electronic.length(); i++) {
            if (i > 0 && i % 4 == 0) {
                sb.append(' ');
            }
            sb.append(electronic.charAt(i));
        }
        return sb.toString();
    }

    public static Map<String, Integer> supportedCountries() {
        return COUNTRY_LENGTHS;
    }

    private static boolean passesMod97Check(String normalizedIban) {
        String rearranged = normalizedIban.substring(4) + normalizedIban.substring(0, 4);
        StringBuilder numeric = new StringBuilder(rearranged.length() * 2);
        for (int i = 0; i < rearranged.length(); i++) {
            char c = rearranged.charAt(i);
            if (c >= '0' && c <= '9') {
                numeric.append(c);
            } else if (c >= 'A' && c <= 'Z') {
                numeric.append(c - 'A' + 10);
            } else {
                return false;
            }
        }
        return new BigInteger(numeric.toString()).mod(NINETY_SEVEN).intValue() == 1;
    }
}
