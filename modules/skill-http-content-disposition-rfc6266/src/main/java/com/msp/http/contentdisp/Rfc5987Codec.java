package com.msp.http.contentdisp;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;

/**
 * RFC 5987 / RFC 8187 extended parameter value ({@code charset'language'value-chars}) encoder and decoder.
 */
public final class Rfc5987Codec {

    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    private Rfc5987Codec() {
    }

    /**
     * Encodes a UTF-8 string into RFC 5987 {@code UTF-8''<percent-encoded>} format.
     */
    public static String encodeUtf8(String value) {
        Objects.requireNonNull(value, "value must not be null");
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder(bytes.length + 16);
        sb.append("UTF-8''");
        for (byte b : bytes) {
            int unsigned = b & 0xFF;
            if (isAttrChar(unsigned)) {
                sb.append((char) unsigned);
            } else {
                sb.append('%');
                sb.append(HEX[(unsigned >>> 4) & 0x0F]);
                sb.append(HEX[unsigned & 0x0F]);
            }
        }
        return sb.toString();
    }

    /**
     * Decodes an RFC 5987 extended value ({@code charset'lang'encoded}) into a Java string.
     */
    public static String decode(String extValue) {
        Objects.requireNonNull(extValue, "extValue must not be null");
        int firstQuote = extValue.indexOf('\'');
        if (firstQuote <= 0) {
            throw new IllegalArgumentException("Invalid RFC 5987 value (missing charset delimiter): " + extValue);
        }
        int secondQuote = extValue.indexOf('\'', firstQuote + 1);
        if (secondQuote < 0) {
            throw new IllegalArgumentException("Invalid RFC 5987 value (missing language delimiter): " + extValue);
        }

        String charsetName = extValue.substring(0, firstQuote).trim().toUpperCase(Locale.ROOT);
        Charset charset = switch (charsetName) {
            case "UTF-8", "UTF8" -> StandardCharsets.UTF_8;
            case "ISO-8859-1" -> StandardCharsets.ISO_8859_1;
            case "US-ASCII", "ASCII" -> StandardCharsets.US_ASCII;
            default -> throw new IllegalArgumentException("Unsupported RFC 5987 charset: " + charsetName);
        };

        String encoded = extValue.substring(secondQuote + 1);
        ByteArrayOutputStream out = new ByteArrayOutputStream(encoded.length());
        for (int i = 0; i < encoded.length(); i++) {
            char c = encoded.charAt(i);
            if (c == '%') {
                if (i + 2 >= encoded.length()) {
                    throw new IllegalArgumentException("Truncated percent-encoding in RFC 5987 value: " + extValue);
                }
                int hi = Character.digit(encoded.charAt(i + 1), 16);
                int lo = Character.digit(encoded.charAt(i + 2), 16);
                if (hi < 0 || lo < 0) {
                    throw new IllegalArgumentException("Invalid hex escape in RFC 5987 value: " + extValue);
                }
                out.write((hi << 4) | lo);
                i += 2;
            } else {
                out.write((byte) c);
            }
        }
        return out.toString(charset);
    }

    /**
     * RFC 5987 §3.2.1 {@code attr-char}:
     * {@code ALPHA / DIGIT / "!" / "#" / "$" / "&" / "+" / "-" / "." / "^" / "_" / "`" / "|" / "~"}
     */
    private static boolean isAttrChar(int b) {
        if ((b >= 'A' && b <= 'Z') || (b >= 'a' && b <= 'z') || (b >= '0' && b <= '9')) {
            return true;
        }
        return switch (b) {
            case '!', '#', '$', '&', '+', '-', '.', '^', '_', '`', '|', '~' -> true;
            default -> false;
        };
    }
}
