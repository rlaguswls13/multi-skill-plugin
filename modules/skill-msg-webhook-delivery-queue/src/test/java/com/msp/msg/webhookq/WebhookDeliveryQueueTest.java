package com.msp.msg.webhookq;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class WebhookDeliveryQueueTest {

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> now;
        MutableClock(Instant start) { this.now = new AtomicReference<>(start); }
        void advance(Duration d) { now.updateAndGet(i -> i.plus(d)); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now.get(); }
    }

    @Test
    void schedulesExponentialBackoffAndDisablesFailingEndpoint() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        var q = new WebhookDeliveryQueue(clock, 5, Duration.ofSeconds(10), 2);
        q.enqueue("t1", "https://hook.example/a", "{}");

        var due1 = q.pollDue(10);
        assertEquals(1, due1.size());
        var retry = q.markFailure(due1.get(0));
        assertEquals(WebhookDeliveryQueue.Status.PENDING, retry.status());
        assertTrue(q.pollDue(10).isEmpty());

        clock.advance(Duration.ofSeconds(10));
        var due2 = q.pollDue(10);
        assertEquals(1, due2.size());
        var disabled = q.markFailure(due2.get(0));
        assertEquals(WebhookDeliveryQueue.Status.ENDPOINT_DISABLED, disabled.status());
        assertTrue(q.isEndpointDisabled("https://hook.example/a"));
    }

    @Test
    void resetsFailureCounterOnSuccess() {
        var q = new WebhookDeliveryQueue(Clock.systemUTC(), 3, Duration.ofSeconds(1), 2);
        var t = q.enqueue("t1", "https://ok.example", "{}");
        q.markFailure(t);
        var ok = q.markSuccess(t);
        assertEquals(WebhookDeliveryQueue.Status.DELIVERED, ok.status());
        assertFalse(q.isEndpointDisabled("https://ok.example"));
    }

    @Test
    void rejectsInvalidConfig() {
        assertThrows(IllegalArgumentException.class,
                () -> new WebhookDeliveryQueue(Clock.systemUTC(), 0, Duration.ofSeconds(1), 2));
    }
}
