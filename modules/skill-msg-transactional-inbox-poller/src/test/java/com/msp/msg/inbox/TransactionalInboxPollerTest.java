package com.msp.msg.inbox;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TransactionalInboxPollerTest {

    private static final class MutableClock extends Clock {
        private Instant now;
        MutableClock(Instant start) { this.now = start; }
        void advance(Duration d) { this.now = this.now.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void deduplicatesIncomingMessagesById() {
        var poller = new TransactionalInboxPoller(3, Duration.ofSeconds(10));
        assertTrue(poller.receive("m1", "OrderCreated", "{}"));
        assertFalse(poller.receive("m1", "OrderCreated", "{}"));
        assertEquals(1, poller.listByStatus(TransactionalInboxPoller.Status.PENDING).size());
    }

    @Test
    void processesBatchAndMarksProcessed() {
        var poller = new TransactionalInboxPoller(3, Duration.ofSeconds(10));
        poller.receive("m1", "A", "1");
        poller.receive("m2", "A", "2");
        poller.receive("m3", "A", "3");
        List<String> handled = new ArrayList<>();
        var summary = poller.pollAndProcess(2, r -> handled.add(r.messageId()));
        assertEquals(2, summary.claimed());
        assertEquals(2, summary.succeeded());
        assertEquals(List.of("m1", "m2"), handled);
        assertEquals(TransactionalInboxPoller.Status.PROCESSED, poller.get("m1").status());
        assertEquals(TransactionalInboxPoller.Status.PENDING, poller.get("m3").status());
    }

    @Test
    void appliesRetryBackoffAndMovesToDeadLetterAfterMaxAttempts() {
        var clock = new MutableClock(Instant.parse("2026-06-01T00:00:00Z"));
        var poller = new TransactionalInboxPoller(2, Duration.ofSeconds(30), clock);
        poller.receive("m-fail", "Pay", "{}");

        var r1 = poller.pollAndProcess(5, r -> { throw new IllegalStateException("db down"); });
        assertEquals(1, r1.retried());
        assertEquals(0, poller.pollAndProcess(5, r -> {}).claimed()); // still in backoff

        clock.advance(Duration.ofSeconds(30));
        var r2 = poller.pollAndProcess(5, r -> { throw new IllegalStateException("still down"); });
        assertEquals(1, r2.deadLettered());
        assertEquals(TransactionalInboxPoller.Status.DEAD_LETTER, poller.get("m-fail").status());
    }
}
