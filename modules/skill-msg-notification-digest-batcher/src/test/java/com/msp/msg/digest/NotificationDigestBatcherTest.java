package com.msp.msg.digest;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class NotificationDigestBatcherTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void flushesImmediatelyWhenMaxBatchSizeReached() {
        Clock fixed = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        var batcher = new NotificationDigestBatcher(fixed, Duration.ofMinutes(5), 2);
        assertNull(batcher.submit("u1", "comment", "c1"));
        var digest = batcher.submit("u1", "comment", "c2");
        assertNotNull(digest);
        assertEquals(2, digest.items().size());
        assertEquals(0, batcher.pendingRecipientCount());
    }

    @Test
    void flushesWhenWindowExpires() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var batcher = new NotificationDigestBatcher(mutableClock(now), Duration.ofMinutes(5), 10);
        batcher.submit("u1", "like", "l1");
        assertTrue(batcher.flushDue().isEmpty());

        now.set(now.get().plus(Duration.ofMinutes(5)));
        var due = batcher.flushDue();
        assertEquals(1, due.size());
        assertEquals("u1", due.get(0).recipientId());
    }

    @Test
    void rejectsNonPositiveBatchSize() {
        assertThrows(IllegalArgumentException.class,
                () -> new NotificationDigestBatcher(Clock.systemUTC(), Duration.ofMinutes(1), 0));
    }
}
