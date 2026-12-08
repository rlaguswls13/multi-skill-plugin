package com.msp.crypto.shamir;

/**
 * Finite field GF(2^8) arithmetic using the AES/Rijndael irreducible polynomial
 * x^8 + x^4 + x^3 + x + 1 (0x11B) and primitive generator 0x03.
 */
final class Gf256 {

    private static final int POLYNOMIAL = 0x11B;
    private static final int[] EXP = new int[512];
    private static final int[] LOG = new int[256];

    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            EXP[i] = x;
            LOG[x] = i;
            x = multiplySlow(x, 0x03);
        }
        for (int i = 255; i < 512; i++) {
            EXP[i] = EXP[i - 255];
        }
    }

    private Gf256() {
    }

    static int add(int a, int b) {
        return (a ^ b) & 0xFF;
    }

    static int sub(int a, int b) {
        return (a ^ b) & 0xFF;
    }

    static int mul(int a, int b) {
        int ua = a & 0xFF;
        int ub = b & 0xFF;
        if (ua == 0 || ub == 0) {
            return 0;
        }
        return EXP[LOG[ua] + LOG[ub]];
    }

    static int inv(int a) {
        int ua = a & 0xFF;
        if (ua == 0) {
            throw new ArithmeticException("Zero has no multiplicative inverse in GF(256)");
        }
        return EXP[255 - LOG[ua]];
    }

    static int div(int a, int b) {
        int ub = b & 0xFF;
        if (ub == 0) {
            throw new ArithmeticException("Division by zero in GF(256)");
        }
        int ua = a & 0xFF;
        if (ua == 0) {
            return 0;
        }
        return EXP[LOG[ua] + 255 - LOG[ub]];
    }

    private static int multiplySlow(int a, int b) {
        int result = 0;
        int aa = a & 0xFF;
        int bb = b & 0xFF;
        for (int i = 0; i < 8; i++) {
            if ((bb & 1) != 0) {
                result ^= aa;
            }
            boolean highBit = (aa & 0x80) != 0;
            aa = (aa << 1) & 0xFF;
            if (highBit) {
                aa ^= (POLYNOMIAL & 0xFF);
            }
            bb >>>= 1;
        }
        return result;
    }
}
