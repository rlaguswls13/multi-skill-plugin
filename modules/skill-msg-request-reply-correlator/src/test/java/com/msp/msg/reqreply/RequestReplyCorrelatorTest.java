package com.msp.msg.reqreply;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class RequestReplyCorrelatorTest {

    @Test
    void correlatesRequestAndReplyByCorrelationId() {
        var corr = new RequestReplyCorrelator<String>();
        var future = corr.register("req-1", Duration.ofSeconds(10));
        assertEquals(1, corr.inflightCount());
        assertTrue(corr.complete("req-1", "pong"));
        assertEquals("pong", future.join());
        assertEquals(0, corr.inflightCount());
    }

    @Test
    void expiresTimedOutRequestsWithTimeoutException() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        Clock clock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId z) { return this; }
            @Override public Instant instant() { return now.get(); }
        };
        var corr = new RequestReplyCorrelator<String>(clock);
        var f = corr.register("req-slow", Duration.ofSeconds(5));
        now.set(now.get().plusSeconds(6));
        assertEquals(1, corr.expireTimedOut());
        CompletionException ex = assertThrows(CompletionException.class, f::join);
        assertInstanceOf(TimeoutException.class, ex.getCause());
    }

    @Test
    void rejectsDuplicateCorrelationId() {
        var corr = new RequestReplyCorrelator<String>();
        corr.register("dup", Duration.ofSeconds(5));
        assertThrows(IllegalStateException.class, () -> corr.register("dup", Duration.ofSeconds(5)));
    }
}
