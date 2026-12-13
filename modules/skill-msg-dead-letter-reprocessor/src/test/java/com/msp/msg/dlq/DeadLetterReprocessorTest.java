package com.msp.msg.dlq;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class DeadLetterReprocessorTest {

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;

        MutableClock(Instant start) {
            this.current = new AtomicReference<>(start);
        }

        void advance(Duration duration) {
            current.updateAndGet(i -> i.plus(duration));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }

    @Test
    void classifiesFailureReasonsAndCountsByCategory() {
        MutableClock clock = new MutableClock(Instant.parse("2026-08-01T10:00:00Z"));
        DeadLetterReprocessor reprocessor = DeadLetterReprocessor.builder().clock(clock).build();

        DeadLetterMessage m1 = reprocessor.enqueue("m-1", "orders.created", "{}", "Read timed out after 5000ms");
        DeadLetterMessage m2 = reprocessor.enqueue("m-2", "orders.created", "{}", "503 Service Unavailable from inventory");
        DeadLetterMessage m3 = reprocessor.enqueue("m-3", "payments.paid", "{bad", "JSON parse error at col 4");
        DeadLetterMessage m4 = reprocessor.enqueue("m-4", "payments.paid", "{}", "Connection reset by peer");

        assertEquals(FailureCategory.TIMEOUT, m1.category());
        assertEquals(FailureCategory.DOWNSTREAM_UNAVAILABLE, m2.category());
        assertEquals(FailureCategory.DESERIALIZATION_ERROR, m3.category());
        assertEquals(FailureCategory.TRANSIENT_NETWORK, m4.category());
        assertEquals(Map.of(
                FailureCategory.TIMEOUT, 1L,
                FailureCategory.DOWNSTREAM_UNAVAILABLE, 1L,
                FailureCategory.DESERIALIZATION_ERROR, 1L,
                FailureCategory.TRANSIENT_NETWORK, 1L
        ), reprocessor.countByCategory());
    }

    @Test
    void filtersByCategoryTopicReasonAndAge() {
        MutableClock clock = new MutableClock(Instant.parse("2026-08-01T10:00:00Z"));
        DeadLetterReprocessor reprocessor = DeadLetterReprocessor.builder().clock(clock).build();

        reprocessor.enqueue("old-timeout", "orders.created", "{}", "Gateway timeout");
        clock.advance(Duration.ofMinutes(5));
        reprocessor.enqueue("new-timeout", "orders.created", "{}", "Gateway timeout");
        reprocessor.enqueue("other-topic", "billing.charged", "{}", "Gateway timeout");
        clock.advance(Duration.ofMinutes(1));

        DlqFilter filter = DlqFilter.builder()
                .category(FailureCategory.TIMEOUT)
                .topic("orders.created")
                .reasonContains("gateway")
                .minAge(Duration.ofMinutes(3))
                .build();

        List<DeadLetterMessage> matched = reprocessor.filter(filter);
        assertEquals(1, matched.size());
        assertEquals("old-timeout", matched.get(0).messageId());
    }

    @Test
    void delayedReplayWithExponentialBackoffAndSuccessRemoval() {
        MutableClock clock = new MutableClock(Instant.parse("2026-08-01T10:00:00Z"));
        DeadLetterReprocessor reprocessor = DeadLetterReprocessor.builder()
                .maxRetries(3)
                .baseDelay(Duration.ofSeconds(10))
                .exponentialBackoff(true)
                .clock(clock)
                .build();

        reprocessor.enqueue("m-1", "orders.created", "{\"id\":1}", "Connection refused",
                Map.of("traceId", "t-1"), Duration.ofSeconds(5));

        // Before initialDelay elapses -> skippedNotDue
        ReplayReport r0 = reprocessor.replay(DlqFilter.all(), msg -> true);
        assertEquals(1, r0.skippedNotDue());
        assertEquals(0, r0.replayedSucceeded());

        // At +5s -> attempt 1 fails -> nextEligibleAt = +5s + 10s = +15s
        clock.advance(Duration.ofSeconds(5));
        ReplayReport r1 = reprocessor.replay(DlqFilter.all(), msg -> false);
        assertEquals(1, r1.replayedFailed());
        assertEquals(1, reprocessor.findById("m-1").orElseThrow().retryCount());
        assertEquals(Instant.parse("2026-08-01T10:00:15Z"), reprocessor.findById("m-1").orElseThrow().nextEligibleAt());

        // At +14s -> still not due
        clock.advance(Duration.ofSeconds(9));
        assertEquals(1, reprocessor.replay(DlqFilter.all(), msg -> true).skippedNotDue());

        // At +15s -> attempt 2 throws -> nextEligibleAt = +15s + 20s = +35s (exponential)
        clock.advance(Duration.ofSeconds(1));
        ReplayReport r2 = reprocessor.replay(DlqFilter.all(), msg -> {
            throw new IllegalStateException("503 downstream unavailable");
        });
        assertEquals(1, r2.replayedFailed());
        assertEquals(FailureCategory.DOWNSTREAM_UNAVAILABLE, reprocessor.findById("m-1").orElseThrow().category());
        assertEquals(Instant.parse("2026-08-01T10:00:35Z"), reprocessor.findById("m-1").orElseThrow().nextEligibleAt());

        // At +35s -> attempt 3 succeeds -> removed from DLQ
        clock.advance(Duration.ofSeconds(20));
        ReplayReport r3 = reprocessor.replay(DlqFilter.all(), msg -> true);
        assertEquals(1, r3.replayedSucceeded());
        assertEquals(List.of("m-1"), r3.succeededIds());
        assertEquals(0, reprocessor.size());
    }

    @Test
    void enforcesMaxRetriesGuardAndPurgesExhausted() {
        MutableClock clock = new MutableClock(Instant.parse("2026-08-01T10:00:00Z"));
        DeadLetterReprocessor reprocessor = DeadLetterReprocessor.builder()
                .maxRetries(2)
                .baseDelay(Duration.ZERO)
                .clock(clock)
                .build();

        reprocessor.enqueue("poison-1", "orders.created", "bad", "Poison pill payload");

        assertEquals(1, reprocessor.replay(DlqFilter.all(), m -> false).replayedFailed());
        assertEquals(1, reprocessor.replay(DlqFilter.all(), m -> false).replayedFailed());

        ReplayReport exhausted = reprocessor.replay(DlqFilter.all(), m -> true);
        assertEquals(0, exhausted.replayedSucceeded());
        assertEquals(1, exhausted.skippedMaxRetries());
        assertEquals(List.of("poison-1"), exhausted.exhaustedIds());

        assertEquals(1, reprocessor.purgeExhausted());
        assertEquals(0, reprocessor.size());
    }

    @Test
    void rejectsInvalidConfigurationAndArguments() {
        assertThrows(IllegalArgumentException.class, () -> DeadLetterReprocessor.builder().maxRetries(0));
        assertThrows(IllegalArgumentException.class, () -> DeadLetterReprocessor.builder().baseDelay(Duration.ofSeconds(-1)));
        assertThrows(IllegalArgumentException.class, () -> DlqFilter.builder()
                .minAge(Duration.ofMinutes(10))
                .maxAge(Duration.ofMinutes(5))
                .build());

        DeadLetterReprocessor reprocessor = DeadLetterReprocessor.builder().build();
        assertThrows(IllegalArgumentException.class, () -> reprocessor.enqueue(" ", "topic", "{}", "err"));
        assertThrows(IllegalArgumentException.class, () -> reprocessor.enqueue("id", "topic", "{}", "err",
                Map.of(), Duration.ofSeconds(-5)));
    }
}
