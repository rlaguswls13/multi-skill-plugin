package com.msp.net.macaddr;

/**
 * Pure Java 21 MAC address (EUI-48 and EUI-64) parser, normalizer, and OUI extractor.
 *
 * <p>Supports colon ({@code 00:1A:2B:3C:4D:5E}), hyphen ({@code 00-1A-2B-3C-4D-5E}),
 * Cisco dot ({@code 001a.2b3c.4d5e}), and bare hexadecimal ({@code 001A2B3C4D5E}) notations
 * for both 48-bit (6-byte) and 64-bit (8-byte) addresses. Mixed delimiters are strictly rejected.</p>
 */
public final class MacAddressParser {

    private MacAddressParser() {
    }

    /**
     * Parses a MAC address string in colon, hyphen, Cisco dot, or bare hex format.
     *
     * @throws IllegalArgumentException if the input is null, blank, or malformed
     */
    public static MacAddress parse(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("MAC address must not be null or blank");
        }
        String trimmed = input.trim();
        boolean hasColon = trimmed.indexOf(':') >= 0;
        boolean hasHyphen = trimmed.indexOf('-') >= 0;
        boolean hasDot = trimmed.indexOf('.') >= 0;

        int delimiterTypes = (hasColon ? 1 : 0) + (hasHyphen ? 1 : 0) + (hasDot ? 1 : 0);
        if (delimiterTypes > 1) {
            throw new IllegalArgumentException("Mixed delimiters are not allowed in MAC address: " + input);
        }

        if (hasColon) {
            return new MacAddress(parseDelimitedBytes(trimmed, ':', 2));
        }
        if (hasHyphen) {
            return new MacAddress(parseDelimitedBytes(trimmed, '-', 2));
        }
        if (hasDot) {
            return new MacAddress(parseDelimitedBytes(trimmed, '.', 4));
        }
        return new MacAddress(parseBareHex(trimmed));
    }

    /**
     * Returns {@code true} if the input is a valid EUI-48 or EUI-64 MAC address.
     */
    public static boolean isValid(String input) {
        try {
            parse(input);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    /**
     * Parses and formats a MAC address into the specified {@link MacFormat}.
     */
    public static String normalize(String input, MacFormat format) {
        return parse(input).format(format);
    }

    /**
     * Extracts the 24-bit OUI in canonical uppercase colon notation (e.g. {@code "00:1A:2B"}).
     */
    public static String extractOui(String input) {
        return parse(input).oui();
    }

    private static byte[] parseDelimitedBytes(String s, char delimiter, int charsPerGroup) {
        String[] groups = splitExact(s, delimiter);
        int expectedEui48Groups = 12 / charsPerGroup;
        int expectedEui64Groups = 16 / charsPerGroup;
        if (groups.length != expectedEui48Groups && groups.length != expectedEui64Groups) {
            throw new IllegalArgumentException("Invalid MAC address group count: " + s);
        }

        int totalBytes = (groups.length * charsPerGroup) / 2;
        byte[] out = new byte[totalBytes];
        int byteIdx = 0;

        for (String group : groups) {
            if (group.length() != charsPerGroup) {
                throw new IllegalArgumentException("Invalid MAC address group '" + group + "' in: " + s);
            }
            for (int i = 0; i < charsPerGroup; i += 2) {
                int hi = hexDigit(group.charAt(i), s);
                int lo = hexDigit(group.charAt(i + 1), s);
                out[byteIdx++] = (byte) ((hi << 4) | lo);
            }
        }
        return out;
    }

    private static byte[] parseBareHex(String s) {
        int len = s.length();
        if (len != 12 && len != 16) {
            throw new IllegalArgumentException("Bare MAC address must be 12 or 16 hex characters: " + s);
        }
        byte[] out = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            int hi = hexDigit(s.charAt(i), s);
            int lo = hexDigit(s.charAt(i + 1), s);
            out[i / 2] = (byte) ((hi << 4) | lo);
        }
        return out;
    }

    private static String[] splitExact(String s, char delimiter) {
        String regex = (delimiter == '.') ? "\\." : String.valueOf(delimiter);
        return s.split(regex, -1);
    }

    private static int hexDigit(char c, String raw) {
        int digit = Character.digit(c, 16);
        if (digit < 0) {
            throw new IllegalArgumentException("Invalid hex character '" + c + "' in MAC address: " + raw);
        }
        return digit;
    }
}
