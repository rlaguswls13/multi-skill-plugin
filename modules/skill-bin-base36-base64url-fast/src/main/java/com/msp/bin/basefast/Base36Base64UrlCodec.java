package com.msp.bin.basefast;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.Objects;

/**
 * Pure Java 21 fast Zero-Padding Base64URL (RFC 4648 Section 5) and Base36 encoder/decoder.
 * <ul>
 *     <li><b>Base64URL</b>: URL- and filename-safe alphabet ({@code A-Z a-z 0-9 - _}), strictly without {@code =} padding,
 *     with canonical trailing-bit verification on decode.</li>
 *     <li><b>Base36</b>: Supports signed {@code long}, arbitrary-precision {@code BigInteger}, and arbitrary {@code byte[]}
 *     with bijective leading-{@code 0x00} byte preservation (each leading {@code 0x00} maps to a leading {@code '0'}).</li>
 * </ul>
 */
public final class Base36Base64UrlCodec {

    private static final char[] B64URL_ENC =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_".toCharArray();

    private static final int[] B64URL_DEC = new int[128];

    private static final char[] B36_ENC = "0123456789abcdefghijklmnopqrstuvwxyz".toCharArray();
    private static final int[] B36_DEC = new int[128];

    static {
        Arrays.fill(B64URL_DEC, -1);
        for (int i = 0; i < B64URL_ENC.length; i++) {
            B64URL_DEC[B64URL_ENC[i]] = i;
        }
        Arrays.fill(B36_DEC, -1);
        for (int i = 0; i < 10; i++) {
            B36_DEC['0' + i] = i;
        }
        for (int i = 0; i < 26; i++) {
            B36_DEC['a' + i] = 10 + i;
            B36_DEC['A' + i] = 10 + i;
        }
    }

    private Base36Base64UrlCodec() {
    }

    // -------------------------------------------------------------------------
    // Zero-Padding Base64URL
    // -------------------------------------------------------------------------

    /**
     * Encodes arbitrary bytes into zero-padding Base64URL (RFC 4648 §5, no {@code =} padding).
     */
    public static String encodeBase64Url(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        int len = data.length;
        if (len == 0) {
            return "";
        }
        int fullGroups = len / 3;
        int rem = len % 3;
        int outLen = fullGroups * 4 + (rem == 0 ? 0 : rem + 1);
        char[] out = new char[outLen];

        int inIdx = 0;
        int outIdx = 0;
        for (int i = 0; i < fullGroups; i++) {
            int b0 = data[inIdx++] & 0xFF;
            int b1 = data[inIdx++] & 0xFF;
            int b2 = data[inIdx++] & 0xFF;
            int triple = (b0 << 16) | (b1 << 8) | b2;
            out[outIdx++] = B64URL_ENC[(triple >>> 18) & 0x3F];
            out[outIdx++] = B64URL_ENC[(triple >>> 12) & 0x3F];
            out[outIdx++] = B64URL_ENC[(triple >>> 6) & 0x3F];
            out[outIdx++] = B64URL_ENC[triple & 0x3F];
        }

        if (rem == 1) {
            int b0 = data[inIdx] & 0xFF;
            out[outIdx++] = B64URL_ENC[b0 >>> 2];
            out[outIdx] = B64URL_ENC[(b0 << 4) & 0x3F];
        } else if (rem == 2) {
            int b0 = data[inIdx++] & 0xFF;
            int b1 = data[inIdx] & 0xFF;
            out[outIdx++] = B64URL_ENC[b0 >>> 2];
            out[outIdx++] = B64URL_ENC[((b0 << 4) | (b1 >>> 4)) & 0x3F];
            out[outIdx] = B64URL_ENC[(b1 << 2) & 0x3F];
        }
        return new String(out);
    }

    /**
     * Decodes a zero-padding Base64URL string back into bytes.
     * Rejects {@code =} padding, non-Base64URL characters, invalid lengths ({@code len % 4 == 1}),
     * and non-zero trailing unused bits.
     */
    public static byte[] decodeBase64Url(String encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        int len = encoded.length();
        if (len == 0) {
            return new byte[0];
        }
        int rem = len % 4;
        if (rem == 1) {
            throw new IllegalArgumentException("Invalid Base64URL length (len % 4 == 1): " + len);
        }
        int fullGroups = len / 4;
        int outLen = fullGroups * 3 + (rem == 0 ? 0 : rem - 1);
        byte[] out = new byte[outLen];

        int inIdx = 0;
        int outIdx = 0;
        for (int i = 0; i < fullGroups; i++) {
            int c0 = decodeB64Char(encoded.charAt(inIdx++));
            int c1 = decodeB64Char(encoded.charAt(inIdx++));
            int c2 = decodeB64Char(encoded.charAt(inIdx++));
            int c3 = decodeB64Char(encoded.charAt(inIdx++));
            int triple = (c0 << 18) | (c1 << 12) | (c2 << 6) | c3;
            out[outIdx++] = (byte) (triple >>> 16);
            out[outIdx++] = (byte) (triple >>> 8);
            out[outIdx++] = (byte) triple;
        }

        if (rem == 2) {
            int c0 = decodeB64Char(encoded.charAt(inIdx++));
            int c1 = decodeB64Char(encoded.charAt(inIdx));
            if ((c1 & 0x0F) != 0) {
                throw new IllegalArgumentException("Non-canonical Base64URL trailing bits");
            }
            out[outIdx] = (byte) ((c0 << 2) | (c1 >>> 4));
        } else if (rem == 3) {
            int c0 = decodeB64Char(encoded.charAt(inIdx++));
            int c1 = decodeB64Char(encoded.charAt(inIdx++));
            int c2 = decodeB64Char(encoded.charAt(inIdx));
            if ((c2 & 0x03) != 0) {
                throw new IllegalArgumentException("Non-canonical Base64URL trailing bits");
            }
            out[outIdx++] = (byte) ((c0 << 2) | (c1 >>> 4));
            out[outIdx] = (byte) (((c1 & 0x0F) << 4) | (c2 >>> 2));
        }
        return out;
    }

    /**
     * Encodes a 64-bit {@code long} (big-endian) into an 11-character zero-padding Base64URL string.
     */
    public static String encodeBase64UrlLong(long value) {
        byte[] buf = new byte[8];
        for (int i = 7; i >= 0; i--) {
            buf[i] = (byte) (value & 0xFF);
            value >>>= 8;
        }
        return encodeBase64Url(buf);
    }

    /**
     * Decodes an 11-character zero-padding Base64URL string back into a 64-bit {@code long}.
     */
    public static long decodeBase64UrlLong(String encoded) {
        byte[] bytes = decodeBase64Url(encoded);
        if (bytes.length != 8) {
            throw new IllegalArgumentException("Expected 8-byte Base64URL long (11 chars), decoded " + bytes.length + " bytes");
        }
        long result = 0L;
        for (int i = 0; i < 8; i++) {
            result = (result << 8) | (bytes[i] & 0xFFL);
        }
        return result;
    }

    private static int decodeB64Char(char ch) {
        if (ch >= 128 || B64URL_DEC[ch] < 0) {
            throw new IllegalArgumentException("Invalid Base64URL character: '" + ch + "'");
        }
        return B64URL_DEC[ch];
    }

    // -------------------------------------------------------------------------
    // Base36 (long, BigInteger, and leading-zero-preserving byte[])
    // -------------------------------------------------------------------------

    /**
     * Encodes a signed {@code long} to lowercase Base36 (matching {@code Long.toString(value, 36)}).
     */
    public static String encodeBase36(long value) {
        return Long.toString(value, 36);
    }

    /**
     * Decodes a case-insensitive Base36 string to a signed {@code long}.
     */
    public static long decodeBase36Long(String encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        if (encoded.isEmpty()) {
            throw new IllegalArgumentException("Base36 string must not be empty");
        }
        try {
            return Long.parseLong(encoded, 36);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid Base36 long: " + encoded, e);
        }
    }

    /**
     * Encodes an arbitrary-precision {@link BigInteger} to lowercase Base36.
     */
    public static String encodeBase36(BigInteger value) {
        Objects.requireNonNull(value, "value must not be null");
        return value.toString(36);
    }

    /**
     * Decodes a case-insensitive Base36 string to a {@link BigInteger}.
     */
    public static BigInteger decodeBase36BigInteger(String encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        if (encoded.isEmpty()) {
            throw new IllegalArgumentException("Base36 string must not be empty");
        }
        try {
            return new BigInteger(encoded, 36);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid Base36 BigInteger: " + encoded, e);
        }
    }

    /**
     * Encodes arbitrary {@code byte[]} into lowercase Base36 while preserving every leading {@code 0x00} byte
     * as a leading {@code '0'} character (bijective across all byte arrays including empty and all-zero arrays).
     */
    public static String encodeBase36(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        if (data.length == 0) {
            return "";
        }
        int leadingZeros = 0;
        while (leadingZeros < data.length && data[leadingZeros] == 0) {
            leadingZeros++;
        }
        if (leadingZeros == data.length) {
            return "0".repeat(leadingZeros);
        }

        // Convert non-zero suffix using in-place base-256 -> base-36 division
        byte[] copy = Arrays.copyOfRange(data, leadingZeros, data.length);
        // Upper bound: ceil(copy.length * log(256)/log(36)) <= copy.length * 2
        char[] encoded = new char[leadingZeros + copy.length * 2];
        int outPos = encoded.length;
        int start = 0;
        while (start < copy.length) {
            int remainder = 0;
            for (int i = start; i < copy.length; i++) {
                int acc = (remainder << 8) | (copy[i] & 0xFF);
                copy[i] = (byte) (acc / 36);
                remainder = acc % 36;
            }
            encoded[--outPos] = B36_ENC[remainder];
            while (start < copy.length && copy[start] == 0) {
                start++;
            }
        }
        for (int i = 0; i < leadingZeros; i++) {
            encoded[--outPos] = '0';
        }
        return new String(encoded, outPos, encoded.length - outPos);
    }

    /**
     * Decodes a case-insensitive Base36 string back into {@code byte[]}, restoring each leading {@code '0'}
     * character as a leading {@code 0x00} byte.
     */
    public static byte[] decodeBase36Bytes(String encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        if (encoded.isEmpty()) {
            return new byte[0];
        }
        int len = encoded.length();
        int[] digits = new int[len];
        for (int i = 0; i < len; i++) {
            char ch = encoded.charAt(i);
            if (ch >= 128 || B36_DEC[ch] < 0) {
                throw new IllegalArgumentException("Invalid Base36 character: '" + ch + "'");
            }
            digits[i] = B36_DEC[ch];
        }

        int leadingZeros = 0;
        while (leadingZeros < len && digits[leadingZeros] == 0) {
            leadingZeros++;
        }
        if (leadingZeros == len) {
            return new byte[leadingZeros];
        }

        // Convert base-36 digits to base-256 bytes
        byte[] out = new byte[leadingZeros + len];
        int outPos = out.length;
        int start = leadingZeros;
        while (start < len) {
            int remainder = 0;
            for (int i = start; i < len; i++) {
                int acc = remainder * 36 + digits[i];
                digits[i] = acc >>> 8;
                remainder = acc & 0xFF;
            }
            out[--outPos] = (byte) remainder;
            while (start < len && digits[start] == 0) {
                start++;
            }
        }
        for (int i = 0; i < leadingZeros; i++) {
            out[--outPos] = 0;
        }
        return Arrays.copyOfRange(out, outPos, out.length);
    }
}
