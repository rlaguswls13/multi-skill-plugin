package com.msp.math.primes;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PrimeMillerRabinSieveTest {

    @Test
    void sievesPrimesAccurately() {
        assertEquals(List.of(2, 3, 5, 7, 11, 13, 17, 19, 23, 29), PrimeMillerRabinSieve.primesUpTo(30));
        assertTrue(PrimeMillerRabinSieve.primesUpTo(1).isEmpty());
    }

    @Test
    void testsLarge64BitPrimesAndComposites() {
        assertTrue(PrimeMillerRabinSieve.isPrime(2_147_483_647L)); // Mersenne prime M31
        assertTrue(PrimeMillerRabinSieve.isPrime(1_000_000_000_039L));
        assertFalse(PrimeMillerRabinSieve.isPrime(561L)); // Carmichael number
        assertFalse(PrimeMillerRabinSieve.isPrime(341_550_071_728_321L)); // Strong pseudoprime base 2..17
    }

    @Test
    void sieveMatchesMillerRabinUpTo500() {
        List<Integer> sieved = PrimeMillerRabinSieve.primesUpTo(500);
        for (int n = 0; n <= 500; n++) {
            assertEquals(sieved.contains(n), PrimeMillerRabinSieve.isPrime(n));
        }
    }
}
