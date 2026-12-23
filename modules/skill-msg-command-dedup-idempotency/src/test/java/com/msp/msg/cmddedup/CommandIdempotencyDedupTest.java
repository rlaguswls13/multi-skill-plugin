package com.msp.msg.cmddedup;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CommandIdempotencyDedupTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void returnsCachedResultOnDuplicateCommandWithinTtl() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        CommandIdempotencyDedup<String> dedup = new CommandIdempotencyDedup<>(mutableClock(now), Duration.ofMinutes(5));
        AtomicInteger calls = new AtomicInteger();

        var r1 = dedup.executeOnce("charge", "{\"order\":1}", () -> "TX-" + calls.incrementAndGet());
        var r2 = dedup.executeOnce("charge", "{\"order\":1}", () -> "TX-" + calls.incrementAndGet());

        assertFalse(r1.deduplicated());
        assertTrue(r2.deduplicated());
        assertEquals("TX-1", r2.result());
        assertEquals(1, calls.get());
    }

    @Test
    void reExecutesAfterTtlExpires() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        CommandIdempotencyDedup<String> dedup = new CommandIdempotencyDedup<>(mutableClock(now), Duration.ofMinutes(1));
        AtomicInteger calls = new AtomicInteger();

        dedup.executeOnce("charge", "p1", () -> "R" + calls.incrementAndGet());
        now.set(now.get().plus(Duration.ofMinutes(2)));
        var r2 = dedup.executeOnce("charge", "p1", () -> "R" + calls.incrementAndGet());
        assertFalse(r2.deduplicated());
        assertEquals("R2", r2.result());
    }

    @Test
    void purgesExpiredEntries() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        CommandIdempotencyDedup<String> dedup = new CommandIdempotencyDedup<>(mutableClock(now), Duration.ofSeconds(10));
        dedup.executeOnce("c", "p", () -> "ok");
        now.set(now.get().plusSeconds(11));
        assertEquals(1, dedup.purgeExpired());
    }
}
