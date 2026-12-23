package com.msp.math.primes;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Pure Java 21 Sieve of Eratosthenes and deterministic 64-bit Miller-Rabin primality test.
 */
public final class PrimeMillerRabinSieve {

    // Deterministic witness set valid for all 64-bit positive signed longs
    private static final long[] WITNESSES = {2L, 3L, 5L, 7L, 11L, 13L, 17L, 19L, 23L, 29L, 31L, 37L};

    private PrimeMillerRabinSieve() {
    }

    public static List<Integer> primesUpTo(int limit) {
        if (limit < 2) {
            return List.of();
        }
        boolean[] isPrime = new boolean[limit + 1];
        Arrays.fill(isPrime, true);
        isPrime[0] = false;
        isPrime[1] = false;
        for (int p = 2; (long) p * p <= limit; p++) {
            if (isPrime[p]) {
                for (int m = p * p; m <= limit; m += p) {
                    isPrime[m] = false;
                }
            }
        }
        List<Integer> primes = new ArrayList<>();
        for (int i = 2; i <= limit; i++) {
            if (isPrime[i]) {
                primes.add(i);
            }
        }
        return List.copyOf(primes);
    }

    public static boolean isPrime(long n) {
        if (n < 2) return false;
        for (long p : WITNESSES) {
            if (n == p) return true;
            if (n % p == 0) return false;
        }
        long d = n - 1;
        int s = Long.numberOfTrailingZeros(d);
        d >>>= s;

        BigInteger bigN = BigInteger.valueOf(n);
        BigInteger bigD = BigInteger.valueOf(d);
        BigInteger nMinusOne = BigInteger.valueOf(n - 1);

        for (long a : WITNESSES) {
            if (a >= n) break;
            BigInteger x = BigInteger.valueOf(a).modPow(bigD, bigN);
            if (x.equals(BigInteger.ONE) || x.equals(nMinusOne)) {
                continue;
            }
            boolean composite = true;
            for (int r = 1; r < s; r++) {
                x = x.multiply(x).mod(bigN);
                if (x.equals(nMinusOne)) {
                    composite = false;
                    break;
                }
            }
            if (composite) {
                return false;
            }
        }
        return true;
    }
}
