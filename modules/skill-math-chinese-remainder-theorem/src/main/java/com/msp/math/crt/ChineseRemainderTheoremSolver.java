package com.msp.math.crt;

import java.math.BigInteger;
import java.util.Objects;

/**
 * Pure Java 21 exact BigInteger Chinese Remainder Theorem (CRT) solver for pairwise coprime moduli.
 */
public final class ChineseRemainderTheoremSolver {

    public record Solution(BigInteger value, BigInteger modulus) {
    }

    private ChineseRemainderTheoremSolver() {
    }

    public static Solution solve(long[] remainders, long[] moduli) {
        Objects.requireNonNull(remainders, "remainders must not be null");
        Objects.requireNonNull(moduli, "moduli must not be null");
        if (remainders.length == 0 || remainders.length != moduli.length) {
            throw new IllegalArgumentException("remainders and moduli must be non-empty and same length");
        }
        BigInteger x = BigInteger.ZERO;
        BigInteger prod = BigInteger.ONE;
        for (int i = 0; i < moduli.length; i++) {
            BigInteger m = BigInteger.valueOf(moduli[i]);
            if (m.compareTo(BigInteger.ONE) <= 0) {
                throw new IllegalArgumentException("Moduli must be > 1");
            }
            BigInteger r = BigInteger.valueOf(remainders[i]).mod(m);
            BigInteger gcd = prod.gcd(m);
            if (!gcd.equals(BigInteger.ONE)) {
                throw new IllegalArgumentException("Moduli must be pairwise coprime");
            }
            BigInteger inv = prod.modInverse(m);
            BigInteger k = r.subtract(x).multiply(inv).mod(m);
            x = x.add(prod.multiply(k));
            prod = prod.multiply(m);
        }
        return new Solution(x.mod(prod), prod);
    }
}
