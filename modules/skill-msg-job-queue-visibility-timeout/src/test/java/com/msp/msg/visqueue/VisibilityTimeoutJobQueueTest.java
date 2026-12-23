package com.msp.msg.visqueue;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VisibilityTimeoutJobQueueTest {

    private static final class MutableClock extends Clock {
        final AtomicReference<Instant> ref = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        void advance(Duration d) { ref.updateAndGet(t -> t.plus(d)); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return ref.get(); }
    }

    @Test
    void acknowledgesJobAndPreventsRedelivery() {
        var clk = new MutableClock();
        var q = new VisibilityTimeoutJobQueue<String>(clk, Duration.ofSeconds(30), 2);
        q.enqueue("j1", "payload");
        var d = q.poll().orElseThrow();
        assertTrue(q.poll().isEmpty());
        assertTrue(q.acknowledge(d.receiptHandle()));
        clk.advance(Duration.ofSeconds(60));
        assertTrue(q.poll().isEmpty());
    }

    @Test
    void redeliversAfterVisibilityTimeoutAndMovesToDlq() {
        var clk = new MutableClock();
        var q = new VisibilityTimeoutJobQueue<String>(clk, Duration.ofSeconds(10), 2);
        q.enqueue("j1", "boom");
        assertEquals(1, q.poll().orElseThrow().receiveCount());
        clk.advance(Duration.ofSeconds(11));
        assertEquals(2, q.poll().orElseThrow().receiveCount());
        clk.advance(Duration.ofSeconds(11));
        assertTrue(q.poll().isEmpty());
        assertEquals(1, q.deadLetterCount());
    }

    @Test
    void nackImmediatelyRequeues() {
        var clk = new MutableClock();
        var q = new VisibilityTimeoutJobQueue<String>(clk, Duration.ofSeconds(30), 3);
        q.enqueue("j1", "retry");
        var d = q.poll().orElseThrow();
        assertTrue(q.nack(d.receiptHandle()));
        assertEquals(2, q.poll().orElseThrow().receiveCount());
    }
}
