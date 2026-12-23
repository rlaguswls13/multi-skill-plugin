package com.msp.crypto.drbg;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ReseedingSecureRandomPoolTest {

    @Test
    void reseedsAutomaticallyWhenCallOrByteLimitReached() {
        AtomicInteger hooks = new AtomicInteger();
        var pool = new ReseedingSecureRandomPool(2, 100, new SecureRandom(), hooks::incrementAndGet);
        pool.nextBytes(16);
        pool.nextBytes(16);
        assertEquals(0L, pool.reseedCount());

        pool.nextBytes(16); // triggers call-based reseed
        assertEquals(1L, pool.reseedCount());
        assertEquals(1, hooks.get());

        pool.nextBytes(90); // triggers byte-based reseed
        assertEquals(2L, pool.reseedCount());
    }

    @Test
    void generatesExpectedLengthHexAndBase64UrlTokens() {
        var pool = new ReseedingSecureRandomPool(100, 10_000);
        assertEquals(32, pool.nextHex(16).length());
        String b64 = pool.nextBase64Url(24);
        assertEquals(32, b64.length());
        assertFalse(b64.contains("="));
    }

    @Test
    void rejectsInvalidThresholdsAndLengths() {
        assertThrows(IllegalArgumentException.class, () -> new ReseedingSecureRandomPool(0, 100));
        var pool = new ReseedingSecureRandomPool(10, 100);
        assertThrows(IllegalArgumentException.class, () -> pool.nextBytes(-1));
    }
}
