package com.msp.bin.float16;

/**
 * Pure Java 21 IEEE 754 binary16 (half-precision float16) encoder/decoder with subnormal, Inf, and NaN support.
 */
public final class Ieee754HalfFloatCodec {

    private Ieee754HalfFloatCodec() {}

    public static short floatToHalf(float value) {
        int bits = Float.floatToRawIntBits(value);
        int sign = (bits >>> 16) & 0x8000;
        int exp = ((bits >>> 23) & 0xFF) - 127 + 15;
        int mant = bits & 0x007FFFFF;

        if (((bits >>> 23) & 0xFF) == 0xFF) {
            return (short) (sign | 0x7C00 | (mant != 0 ? 0x0200 : 0));
        }
        if (exp <= 0) {
            if (exp < -10) return (short) sign;
            mant |= 0x00800000;
            int shift = 14 - exp;
            int halfMant = mant >>> shift;
            if (((mant >>> (shift - 1)) & 1) == 1) halfMant++;
            return (short) (sign | halfMant);
        }
        if (exp >= 31) {
            return (short) (sign | 0x7C00);
        }
        int halfMant = mant >>> 13;
        if ((mant & 0x1000) != 0) {
            halfMant++;
            if (halfMant == 0x400) {
                halfMant = 0;
                exp++;
                if (exp >= 31) return (short) (sign | 0x7C00);
            }
        }
        return (short) (sign | (exp << 10) | halfMant);
    }

    public static float halfToFloat(short half) {
        int h = half & 0xFFFF;
        int sign = (h & 0x8000) << 16;
        int exp = (h >>> 10) & 0x1F;
        int mant = h & 0x03FF;

        if (exp == 0) {
            if (mant == 0) return Float.intBitsToFloat(sign);
            exp = 1;
            while ((mant & 0x0400) == 0) {
                mant <<= 1;
                exp--;
            }
            mant &= 0x03FF;
            return Float.intBitsToFloat(sign | ((exp + 127 - 15) << 23) | (mant << 13));
        }
        if (exp == 31) {
            return Float.intBitsToFloat(sign | 0x7F800000 | (mant << 13));
        }
        return Float.intBitsToFloat(sign | ((exp + 127 - 15) << 23) | (mant << 13));
    }
}
