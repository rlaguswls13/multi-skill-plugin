package com.msp.http.retrypolicy;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpCircuitAwareRetryPolicyTest {

    @Test
    void retriesTransientStatusWithExponentialBackoffAndRetryAfterCap() {
        var policy = new HttpCircuitAwareRetryPolicy(3, Duration.ofMillis(100), Duration.ofSeconds(2));
        var d1 = policy.decide("GET", 503, 1, false, null);
        assertTrue(d1.shouldRetry());
        assertEquals(Duration.ofMillis(100), d1.delay());

        var d2 = policy.decide("GET", 429, 2, false, Duration.ofSeconds(5));
        assertTrue(d2.shouldRetry());
        assertEquals(Duration.ofSeconds(2), d2.delay()); // capped at maxDelay
    }

    @Test
    void blocksRetryWhenCircuitOpenOrAttemptsExhausted() {
        var policy = new HttpCircuitAwareRetryPolicy(2, Duration.ofMillis(50), Duration.ofSeconds(1));
        assertFalse(policy.decide("GET", 503, 1, true, null).shouldRetry());
        assertFalse(policy.decide("GET", 503, 2, false, null).shouldRetry());
    }

    @Test
    void blocksNonIdempotentPostOn502ButAllows429() {
        var policy = new HttpCircuitAwareRetryPolicy(3, Duration.ofMillis(50), Duration.ofSeconds(1));
        assertFalse(policy.decide("POST", 502, 1, false, null).shouldRetry());
        assertTrue(policy.decide("POST", 429, 1, false, null).shouldRetry());
    }
}
