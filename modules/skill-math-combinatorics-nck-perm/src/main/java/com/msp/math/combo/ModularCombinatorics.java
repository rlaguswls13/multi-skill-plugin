package com.msp.math.combo;

/**
 * Pure Java 21 modular combinatorics engine (nCr, nPr, factorial, modular inverse) under prime modulus.
 */
public final class ModularCombinatorics {

    private final long mod;
    private final long[] fact;
    private final long[] invFact;

    public ModularCombinatorics(int maxN, long primeMod) {
        if (maxN < 0 || primeMod < 2) {
            throw new IllegalArgumentException("maxN >= 0 and primeMod >= 2 required");
        }
        this.mod = primeMod;
        this.fact = new long[maxN + 1];
        this.invFact = new long[maxN + 1];
        fact[0] = 1L;
        for (int i = 1; i <= maxN; i++) {
            fact[i] = mulMod(fact[i - 1], i, mod);
        }
        invFact[maxN] = modPow(fact[maxN], mod - 2, mod);
        for (int i = maxN; i > 0; i--) {
            invFact[i - 1] = mulMod(invFact[i], i, mod);
        }
    }

    public long nCr(int n, int r) {
        if (r < 0 || r > n || n >= fact.length) return 0L;
        return mulMod(mulMod(fact[n], invFact[r], mod), invFact[n - r], mod);
    }

    public long nPr(int n, int r) {
        if (r < 0 || r > n || n >= fact.length) return 0L;
        return mulMod(fact[n], invFact[n - r], mod);
    }

    public long factorial(int n) {
        if (n < 0 || n >= fact.length) {
            throw new IllegalArgumentException("n out of range: " + n);
        }
        return fact[n];
    }

    public static long modPow(long base, long exp, long mod) {
        long res = 1L;
        long b = Math.floorMod(base, mod);
        long e = exp;
        while (e > 0) {
            if ((e & 1L) != 0) res = mulMod(res, b, mod);
            b = mulMod(b, b, mod);
            e >>>= 1;
        }
        return res;
    }

    private static long mulMod(long a, long b, long mod) {
        return java.math.BigInteger.valueOf(a)
                .multiply(java.math.BigInteger.valueOf(b))
                .mod(java.math.BigInteger.valueOf(mod))
                .longValueExact();
    }
}
