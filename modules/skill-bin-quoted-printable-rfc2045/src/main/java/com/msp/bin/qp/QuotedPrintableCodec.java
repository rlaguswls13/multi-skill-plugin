package com.msp.bin.qp;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * RFC 2045 Quoted-Printable encoder and decoder with 76-char soft line breaks (Pure Java 21).
 */
public final class QuotedPrintableCodec {

    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    private QuotedPrintableCodec() {
    }

    public static String encode(byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes");
        StringBuilder sb = new StringBuilder();
        int lineLen = 0;
        for (int i = 0; i < bytes.length; i++) {
            int b = bytes[i] & 0xFF;
            boolean isTrailingWs = (b == ' ' || b == '\t') && (i == bytes.length - 1 || bytes[i + 1] == '\r' || bytes[i + 1] == '\n');
            boolean safePrintable = !isTrailingWs && ((b >= 33 && b <= 60) || (b >= 62 && b <= 126) || b == ' ' || b == '\t');
            if (safePrintable) {
                if (lineLen >= 75) {
                    sb.append("=\r\n");
                    lineLen = 0;
                }
                sb.append((char) b);
                lineLen++;
            } else {
                if (lineLen >= 73) {
                    sb.append("=\r\n");
                    lineLen = 0;
                }
                sb.append('=').append(HEX[b >>> 4]).append(HEX[b & 0x0F]);
                lineLen += 3;
            }
        }
        return sb.toString();
    }

    public static String encodeUtf8(String text) {
        return encode(Objects.requireNonNull(text, "text").getBytes(StandardCharsets.UTF_8));
    }

    public static byte[] decode(String encoded) {
        Objects.requireNonNull(encoded, "encoded");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int len = encoded.length();
        for (int i = 0; i < len; i++) {
            char c = encoded.charAt(i);
            if (c == '=') {
                if (i + 1 < len && encoded.charAt(i + 1) == '\r') {
                    i += (i + 2 < len && encoded.charAt(i + 2) == '\n') ? 2 : 1;
                    continue;
                }
                if (i + 1 < len && encoded.charAt(i + 1) == '\n') {
                    i++;
                    continue;
                }
                if (i + 2 >= len) {
                    throw new IllegalArgumentException("Truncated Quoted-Printable escape at " + i);
                }
                int hi = Character.digit(encoded.charAt(i + 1), 16);
                int lo = Character.digit(encoded.charAt(i + 2), 16);
                if (hi < 0 || lo < 0) {
                    throw new IllegalArgumentException("Invalid hex escape at " + i);
                }
                out.write((hi << 4) | lo);
                i += 2;
            } else {
                out.write(c & 0xFF);
            }
        }
        return out.toByteArray();
    }

    public static String decodeUtf8(String encoded) {
        return new String(decode(encoded), StandardCharsets.UTF_8);
    }
}
