package com.msp.ipratelimit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class IpRateLimiterTest {

    @Test
    @DisplayName("IP rate limiter allows requests up to capacity and rejects overflow")
    void testRateLimit() {
        IpRateLimiter limiter = IpRateLimiter.of(3, Duration.ofSeconds(10));
        String ip1 = "192.168.1.100";
        String ip2 = "192.168.1.200";

        // IP 1: 3 permits allowed
        assertTrue(limiter.tryAcquire(ip1).allowed());
        assertTrue(limiter.tryAcquire(ip1).allowed());
        assertTrue(limiter.tryAcquire(ip1).allowed());

        // 4th request from IP 1 rejected
        IpRateLimitResult rejected = limiter.tryAcquire(ip1);
        assertFalse(rejected.allowed());
        assertTrue(rejected.retryAfter().toMillis() > 0);

        // IP 2 is isolated and still has full permits
        assertTrue(limiter.tryAcquire(ip2).allowed());
        assertEquals(2, limiter.trackedIpCount());
    }

    @Test
    @DisplayName("Cleanup removes idle IP buckets")
    void testCleanupExpired() throws Exception {
        IpRateLimiter limiter = IpRateLimiter.of(5, Duration.ofMillis(20));
        limiter.tryAcquire("10.0.0.1");
        assertEquals(1, limiter.trackedIpCount());

        Thread.sleep(60); // wait longer than window * 2 (40ms)
        int removed = limiter.cleanupExpired();
        assertEquals(1, removed);
        assertEquals(0, limiter.trackedIpCount());
    }

    @Test
    @DisplayName("Invalid constructor arguments throw expected exceptions")
    void testInvalidConstructorArguments() {
        assertThrows(IllegalArgumentException.class, () -> IpRateLimiter.of(0, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class, () -> IpRateLimiter.of(-10, Duration.ofSeconds(1)));
        assertThrows(NullPointerException.class, () -> IpRateLimiter.of(5, null));
    }

    @Test
    @DisplayName("Null and blank client IPs are rejected without tracking buckets")
    void testNullAndBlankClientIpsRejected() {
        IpRateLimiter limiter = IpRateLimiter.of(5, Duration.ofSeconds(10));

        for (String badIp : new String[]{null, "", "   "}) {
            IpRateLimitResult res = limiter.tryAcquire(badIp);
            assertFalse(res.allowed());
            assertEquals(0, res.remainingPermits());
            assertEquals(Duration.ofSeconds(1), res.retryAfter());
        }
        assertEquals(0, limiter.trackedIpCount());
    }

    @Test
    @DisplayName("Multi-permit acquisition tracks remaining permits and trims client IP")
    void testMultiPermitAndIpTrimming() {
        IpRateLimiter limiter = IpRateLimiter.of(5, Duration.ofSeconds(60));

        IpRateLimitResult first = limiter.tryAcquire("  192.168.10.5  ", 3);
        assertTrue(first.allowed());
        assertEquals(2, first.remainingPermits());
        assertEquals(Duration.ZERO, first.retryAfter());

        // Requesting more than remaining fails
        IpRateLimitResult over = limiter.tryAcquire("192.168.10.5", 3);
        assertFalse(over.allowed());
        assertEquals(0, over.remainingPermits());
        assertTrue(over.retryAfter().toMillis() > 0);

        // Requesting exact remaining permits succeeds
        IpRateLimitResult exact = limiter.tryAcquire("192.168.10.5", 2);
        assertTrue(exact.allowed());
        assertEquals(0, exact.remainingPermits());
        assertEquals(1, limiter.trackedIpCount());
    }

    @Test
    @DisplayName("Tokens refill after window elapses and active buckets are retained by cleanup")
    void testTokenRefillAndActiveBucketRetention() throws Exception {
        IpRateLimiter limiter = IpRateLimiter.of(2, Duration.ofMillis(40));
        assertTrue(limiter.tryAcquire("10.1.1.1", 2).allowed());
        assertFalse(limiter.tryAcquire("10.1.1.1").allowed());

        Thread.sleep(50); // allow refill
        assertTrue(limiter.tryAcquire("10.1.1.1").allowed());

        // Active limiter with long window should not be cleaned up
        IpRateLimiter longWindowLimiter = IpRateLimiter.of(5, Duration.ofSeconds(30));
        longWindowLimiter.tryAcquire("10.2.2.2");
        assertEquals(0, longWindowLimiter.cleanupExpired());
        assertEquals(1, longWindowLimiter.trackedIpCount());
    }
}
