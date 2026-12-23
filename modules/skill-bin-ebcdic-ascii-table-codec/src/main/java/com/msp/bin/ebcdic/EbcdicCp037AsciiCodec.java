package com.msp.bin.ebcdic;

import java.util.Arrays;

/**
 * Pure Java 21 explicit 256-entry IBM CP037 EBCDIC <-> US-ASCII codec (JVM-independent, zero Charset dependency).
 */
public final class EbcdicCp037AsciiCodec {

    private static final int[] EBCDIC_TO_ASCII = new int[256];
    private static final int[] ASCII_TO_EBCDIC = new int[128];

    static {
        Arrays.fill(EBCDIC_TO_ASCII, -1);
        Arrays.fill(ASCII_TO_EBCDIC, -1);

        // Control chars
        map(0x00, 0x00); map(0x05, '\t'); map(0x0D, '\r'); map(0x25, '\n');
        // Space
        map(0x40, ' ');
        // Lowercase a-i, j-r, s-z
        for (int i = 0; i < 9; i++) map(0x81 + i, 'a' + i);
        for (int i = 0; i < 9; i++) map(0x91 + i, 'j' + i);
        for (int i = 0; i < 8; i++) map(0xA2 + i, 's' + i);
        // Uppercase A-I, J-R, S-Z
        for (int i = 0; i < 9; i++) map(0xC1 + i, 'A' + i);
        for (int i = 0; i < 9; i++) map(0xD1 + i, 'J' + i);
        for (int i = 0; i < 8; i++) map(0xE2 + i, 'S' + i);
        // Digits 0-9
        for (int i = 0; i < 10; i++) map(0xF0 + i, '0' + i);
        // Standard CP037 punctuation
        map(0x4B, '.'); map(0x4C, '<'); map(0x4D, '('); map(0x4E, '+'); map(0x4F, '|');
        map(0x50, '&'); map(0x5A, '!'); map(0x5B, '$'); map(0x5C, '*'); map(0x5D, ')');
        map(0x5E, ';'); map(0x60, '-'); map(0x61, '/'); map(0x6B, ','); map(0x6C, '%');
        map(0x6D, '_'); map(0x6E, '>'); map(0x6F, '?'); map(0x7A, ':'); map(0x7B, '#');
        map(0x7C, '@'); map(0x7D, '\''); map(0x7E, '='); map(0x7F, '"');
        map(0xBA, '['); map(0xBB, ']'); map(0xC0, '{'); map(0xD0, '}'); map(0xE0, '\\');
        map(0x5F, '^'); map(0x79, '`'); map(0xA1, '~');
    }

    private static void map(int ebcdic, int ascii) {
        EBCDIC_TO_ASCII[ebcdic & 0xFF] = ascii;
        ASCII_TO_EBCDIC[ascii & 0x7F] = ebcdic & 0xFF;
    }

    private EbcdicCp037AsciiCodec() {}

    public static byte[] asciiToEbcdic(String ascii) {
        if (ascii == null) return new byte[0];
        byte[] out = new byte[ascii.length()];
        for (int i = 0; i < ascii.length(); i++) {
            char c = ascii.charAt(i);
            if (c >= 128 || ASCII_TO_EBCDIC[c] < 0) {
                throw new IllegalArgumentException("Unmappable ASCII character for CP037: " + (int) c);
            }
            out[i] = (byte) ASCII_TO_EBCDIC[c];
        }
        return out;
    }

    public static String ebcdicToAscii(byte[] ebcdic) {
        if (ebcdic == null) return "";
        StringBuilder sb = new StringBuilder(ebcdic.length);
        for (byte b : ebcdic) {
            int mapped = EBCDIC_TO_ASCII[b & 0xFF];
            if (mapped < 0) {
                throw new IllegalArgumentException("Unmappable EBCDIC CP037 byte: 0x" + Integer.toHexString(b & 0xFF));
            }
            sb.append((char) mapped);
        }
        return sb.toString();
    }
}
