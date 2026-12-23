package com.msp.msg.retryhdr;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RetryHeaderPropagatorTest {

    @Test
    void incrementsCountAndPreservesFirstFailureAndRootError() {
        Instant t1 = Instant.parse("2026-01-01T00:00:00Z");
        Instant t2 = t1.plusSeconds(30);

        Map<String, String> h1 = RetryHeaderPropagator.recordFailure(Map.of(), "orders", "DB timeout", t1);
        Map<String, String> h2 = RetryHeaderPropagator.recordFailure(h1, "orders-retry", "Conn reset", t2);

        assertEquals(2, RetryHeaderPropagator.retryCount(h2));
        assertEquals(t1.toString(), h2.get(RetryHeaderPropagator.HEADER_FIRST_FAILURE_AT));
        assertEquals(t2.toString(), h2.get(RetryHeaderPropagator.HEADER_LAST_FAILURE_AT));
        assertEquals("DB timeout", h2.get(RetryHeaderPropagator.HEADER_ROOT_ERROR));
        assertEquals("orders", h2.get(RetryHeaderPropagator.HEADER_ORIGINAL_TOPIC));
    }

    @Test
    void detectsRetryExhaustion() {
        Map<String, String> h = Map.of(RetryHeaderPropagator.HEADER_RETRY_COUNT, "3");
        assertTrue(RetryHeaderPropagator.isExhausted(h, 3));
        assertFalse(RetryHeaderPropagator.isExhausted(h, 5));
    }

    @Test
    void defaultsToZeroOnMissingOrMalformedCount() {
        assertEquals(0, RetryHeaderPropagator.retryCount(Map.of()));
        assertEquals(0, RetryHeaderPropagator.retryCount(Map.of(RetryHeaderPropagator.HEADER_RETRY_COUNT, "bad")));
    }
}
