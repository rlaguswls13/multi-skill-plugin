package com.msp.bin.base85;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.Objects;

/**
 * Pure Java 21 Base85 binary-to-text codec supporting three major standards:
 * <ul>
 *     <li><b>Adobe Ascii85</b> ({@code '!'..'u'}, {@code 'z'} zero-block compression, optional {@code <~...~>} framing)</li>
 *     <li><b>ZeroMQ Z85</b> (RFC 32 printable alphabet without quotes/backslashes, strict 4-byte / 5-char block framing)</li>
 *     <li><b>RFC 1924 Base85</b> (Git / Python {@code b85encode} 4-byte block variant supporting arbitrary byte lengths)</li>
 * </ul>
 */
public final class Base85Codec {

    private static final long MAX_UINT32 = 0xFFFF_FFFFL;
    private static final long[] POW85 = {85L * 85 * 85 * 85, 85L * 85 * 85, 85L * 85, 85L, 1L};

    private static final char[] Z85_ENC =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ.-:+=^!/*?&<>()[]{}@%$#".toCharArray();
    private static final int[] Z85_DEC = buildDecodeTable(Z85_ENC);

    private static final char[] RFC1924_ENC =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz!#$%&()*+-;<=>?@^_`{|}~".toCharArray();
    private static final int[] RFC1924_DEC = buildDecodeTable(RFC1924_ENC);

    private Base85Codec() {
    }

    private static int[] buildDecodeTable(char[] alphabet) {
        int[] table = new int[128];
        Arrays.fill(table, -1);
        for (int i = 0; i < alphabet.length; i++) {
            table[alphabet[i]] = i;
        }
        return table;
    }

    // -------------------------------------------------------------------------
    // 1. Adobe Ascii85
    // -------------------------------------------------------------------------

    /**
     * Encodes arbitrary bytes using Adobe Ascii85 (without {@code <~...~>} framing).
     * Full 4-byte zero blocks ({@code 0x00000000}) are compressed to {@code 'z'}.
     */
    public static String encodeAscii85(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        if (data.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder((data.length * 5) / 4 + 4);
        int i = 0;
        int fullEnd = data.length - (data.length % 4);
        while (i < fullEnd) {
            long val = readUint32(data, i);
            i += 4;
            if (val == 0L) {
                sb.append('z');
            } else {
                appendBase85Ascii(sb, val, 5);
            }
        }
        int rem = data.length - fullEnd;
        if (rem > 0) {
            long val = 0L;
            for (int r = 0; r < rem; r++) {
                val |= (data[fullEnd + r] & 0xFFL) << (24 - 8 * r);
            }
            appendBase85Ascii(sb, val, rem + 1);
        }
        return sb.toString();
    }

    /**
     * Encodes arbitrary bytes using Adobe Ascii85 wrapped in {@code <~} and {@code ~>} delimiters.
     */
    public static String encodeAscii85Framed(byte[] data) {
        return "<~" + encodeAscii85(data) + "~>";
    }

    /**
     * Decodes an Adobe Ascii85 string (with or without {@code <~...~>} framing).
     * Ignores ASCII whitespace and expands {@code 'z'} into four {@code 0x00} bytes.
     */
    public static byte[] decodeAscii85(String encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        String s = encoded.trim();
        if (s.startsWith("<~")) {
            if (!s.endsWith("~>") || s.length() < 4) {
                throw new IllegalArgumentException("Unclosed Ascii85 <~...~> frame");
            }
            s = s.substring(2, s.length() - 2);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream((s.length() * 4) / 5 + 4);
        int[] group = new int[5];
        int gCount = 0;

        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == ' ' || ch == '\t' || ch == '\r' || ch == '\n' || ch == '\f') {
                continue;
            }
            if (ch == 'z') {
                if (gCount != 0) {
                    throw new IllegalArgumentException("Ascii85 'z' shorthand is invalid inside a partial 5-char group");
                }
                out.write(0);
                out.write(0);
                out.write(0);
                out.write(0);
                continue;
            }
            if (ch < '!' || ch > 'u') {
                throw new IllegalArgumentException("Invalid Ascii85 character: '" + ch + "'");
            }
            group[gCount++] = ch - '!';
            if (gCount == 5) {
                long val = decodeGroup5(group);
                writeUint32(out, val, 4);
                gCount = 0;
            }
        }

        if (gCount == 1) {
            throw new IllegalArgumentException("Invalid trailing single Ascii85 character");
        }
        if (gCount > 1) {
            for (int k = gCount; k < 5; k++) {
                group[k] = 84; // 'u' - '!'
            }
            long val = decodeGroup5(group);
            writeUint32(out, val, gCount - 1);
        }
        return out.toByteArray();
    }

    // -------------------------------------------------------------------------
    // 2. ZeroMQ Z85 (RFC 32)
    // -------------------------------------------------------------------------

    /**
     * Encodes a byte array whose length is a multiple of 4 using ZeroMQ Z85.
     */
    public static String encodeZ85(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        if (data.length % 4 != 0) {
            throw new IllegalArgumentException("Z85 input length must be a multiple of 4, got: " + data.length);
        }
        if (data.length == 0) {
            return "";
        }
        char[] out = new char[(data.length / 4) * 5];
        int outPos = 0;
        for (int i = 0; i < data.length; i += 4) {
            long val = readUint32(data, i);
            for (int d = 4; d >= 0; d--) {
                out[outPos + d] = Z85_ENC[(int) (val % 85)];
                val /= 85;
            }
            outPos += 5;
        }
        return new String(out);
    }

    /**
     * Decodes a ZeroMQ Z85 string whose length is a multiple of 5 back into bytes.
     */
    public static byte[] decodeZ85(String encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        int len = encoded.length();
        if (len % 5 != 0) {
            throw new IllegalArgumentException("Z85 encoded length must be a multiple of 5, got: " + len);
        }
        if (len == 0) {
            return new byte[0];
        }
        byte[] out = new byte[(len / 5) * 4];
        int outPos = 0;
        int[] group = new int[5];
        for (int i = 0; i < len; i += 5) {
            for (int d = 0; d < 5; d++) {
                char ch = encoded.charAt(i + d);
                if (ch >= 128 || Z85_DEC[ch] < 0) {
                    throw new IllegalArgumentException("Invalid Z85 character: '" + ch + "'");
                }
                group[d] = Z85_DEC[ch];
            }
            long val = decodeGroup5(group);
            out[outPos++] = (byte) (val >>> 24);
            out[outPos++] = (byte) (val >>> 16);
            out[outPos++] = (byte) (val >>> 8);
            out[outPos++] = (byte) val;
        }
        return out;
    }

    // -------------------------------------------------------------------------
    // 3. RFC 1924 Base85 (4-byte block encoding, arbitrary length)
    // -------------------------------------------------------------------------

    /**
     * Encodes arbitrary bytes using the RFC 1924 Base85 alphabet (4-byte blocks with partial final block support).
     */
    public static String encodeRfc1924(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        if (data.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder((data.length * 5) / 4 + 4);
        int fullEnd = data.length - (data.length % 4);
        for (int i = 0; i < fullEnd; i += 4) {
            long val = readUint32(data, i);
            appendBase85Alphabet(sb, val, 5, RFC1924_ENC);
        }
        int rem = data.length - fullEnd;
        if (rem > 0) {
            long val = 0L;
            for (int r = 0; r < rem; r++) {
                val |= (data[fullEnd + r] & 0xFFL) << (24 - 8 * r);
            }
            appendBase85Alphabet(sb, val, rem + 1, RFC1924_ENC);
        }
        return sb.toString();
    }

    /**
     * Decodes an RFC 1924 Base85 string back into bytes.
     */
    public static byte[] decodeRfc1924(String encoded) {
        Objects.requireNonNull(encoded, "encoded must not be null");
        int len = encoded.length();
        if (len == 0) {
            return new byte[0];
        }
        int rem = len % 5;
        if (rem == 1) {
            throw new IllegalArgumentException("Invalid RFC 1924 Base85 length (len % 5 == 1): " + len);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream((len * 4) / 5 + 4);
        int fullEnd = len - rem;
        int[] group = new int[5];

        for (int i = 0; i < fullEnd; i += 5) {
            for (int d = 0; d < 5; d++) {
                group[d] = decodeTableChar(encoded.charAt(i + d), RFC1924_DEC, "RFC 1924 Base85");
            }
            writeUint32(out, decodeGroup5(group), 4);
        }
        if (rem > 1) {
            for (int d = 0; d < rem; d++) {
                group[d] = decodeTableChar(encoded.charAt(fullEnd + d), RFC1924_DEC, "RFC 1924 Base85");
            }
            for (int d = rem; d < 5; d++) {
                group[d] = 84; // '~'
            }
            writeUint32(out, decodeGroup5(group), rem - 1);
        }
        return out.toByteArray();
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private static long readUint32(byte[] data, int offset) {
        return ((data[offset] & 0xFFL) << 24)
                | ((data[offset + 1] & 0xFFL) << 16)
                | ((data[offset + 2] & 0xFFL) << 8)
                | (data[offset + 3] & 0xFFL);
    }

    private static void appendBase85Ascii(StringBuilder sb, long val, int charsToEmit) {
        char[] digits = new char[5];
        for (int d = 4; d >= 0; d--) {
            digits[d] = (char) ('!' + (int) (val % 85));
            val /= 85;
        }
        sb.append(digits, 0, charsToEmit);
    }

    private static void appendBase85Alphabet(StringBuilder sb, long val, int charsToEmit, char[] alphabet) {
        char[] digits = new char[5];
        for (int d = 4; d >= 0; d--) {
            digits[d] = alphabet[(int) (val % 85)];
            val /= 85;
        }
        sb.append(digits, 0, charsToEmit);
    }

    private static long decodeGroup5(int[] group) {
        long val = group[0] * POW85[0]
                + group[1] * POW85[1]
                + group[2] * POW85[2]
                + group[3] * POW85[3]
                + group[4];
        if (val > MAX_UINT32) {
            throw new IllegalArgumentException("Base85 5-character block overflows 32-bit unsigned integer");
        }
        return val;
    }

    private static void writeUint32(ByteArrayOutputStream out, long val, int byteCount) {
        for (int i = 0; i < byteCount; i++) {
            out.write((int) ((val >>> (24 - 8 * i)) & 0xFF));
        }
    }

    private static int decodeTableChar(char ch, int[] table, String label) {
        if (ch >= 128 || table[ch] < 0) {
            throw new IllegalArgumentException("Invalid " + label + " character: '" + ch + "'");
        }
        return table[ch];
    }
}
