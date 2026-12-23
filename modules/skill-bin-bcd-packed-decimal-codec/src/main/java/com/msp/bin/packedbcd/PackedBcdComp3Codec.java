package com.msp.bin.packedbcd;

import java.math.BigDecimal;

/**
 * Pure Java 21 IBM mainframe Packed BCD (COMP-3) encoder/decoder for signed fixed-point decimals.
 */
public final class PackedBcdComp3Codec {

    private PackedBcdComp3Codec() {}

    public static byte[] encode(String digits, boolean negative) {
        if (digits == null || digits.isEmpty()) throw new IllegalArgumentException("Digits required");
        String d = digits.startsWith("-") || digits.startsWith("+") ? digits.substring(1) : digits;
        if (!d.matches("\\d+")) throw new IllegalArgumentException("Non-digit character in BCD input");
        if ((d.length() & 1) == 0) d = "0" + d; // even digits + sign nibble => total nibbles even
        int byteLen = (d.length() + 1) / 2;
        byte[] out = new byte[byteLen];
        int p = 0;
        for (int i = 0; i < byteLen - 1; i++) {
            int hi = d.charAt(p++) - '0';
            int lo = d.charAt(p++) - '0';
            out[i] = (byte) ((hi << 4) | lo);
        }
        int lastDigit = d.charAt(p) - '0';
        int signNibble = negative ? 0x0D : 0x0C;
        out[byteLen - 1] = (byte) ((lastDigit << 4) | signNibble);
        return out;
    }

    public static BigDecimal decode(byte[] packed, int scale) {
        if (packed == null || packed.length == 0) throw new IllegalArgumentException("Packed BCD bytes required");
        StringBuilder sb = new StringBuilder(packed.length * 2);
        for (int i = 0; i < packed.length - 1; i++) {
            int b = packed[i] & 0xFF;
            int hi = b >>> 4, lo = b & 0x0F;
            if (hi > 9 || lo > 9) throw new IllegalArgumentException("Invalid BCD digit nibble");
            sb.append(hi).append(lo);
        }
        int last = packed[packed.length - 1] & 0xFF;
        int d = last >>> 4;
        int sign = last & 0x0F;
        if (d > 9) throw new IllegalArgumentException("Invalid last BCD digit nibble");
        sb.append(d);
        boolean negative = (sign == 0x0D);
        if (sign != 0x0C && sign != 0x0D && sign != 0x0F) {
            throw new IllegalArgumentException("Invalid BCD sign nibble: 0x" + Integer.toHexString(sign));
        }
        BigDecimal unscaled = new BigDecimal(sb.toString());
        if (negative) unscaled = unscaled.negate();
        return unscaled.movePointLeft(scale);
    }
}
