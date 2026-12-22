package com.msp.conc.leasewatchdog;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class LeaseRenewalWatchdogTest {

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> now;
        MutableClock(Instant start) { this.now = new AtomicReference<>(start); }
        void advance(Duration d) { now.updateAndGet(i -> i.plus(d)); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now.get(); }
    }

    @Test
    void renewsLeaseWhenApproachingExpiryThreshold() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        var wd = new LeaseRenewalWatchdog(clock);
        wd.register("lock:order-1", Duration.ofSeconds(10), 0.6, () -> true);

        clock.advance(Duration.ofSeconds(4));
        assertEquals(0, wd.tick());
        assertTrue(wd.isHeld("lock:order-1"));

        clock.advance(Duration.ofSeconds(3)); // 7s elapsed -> 3s left <= 4s threshold
        assertEquals(1, wd.tick());
        assertEquals(1, wd.inspect("lock:order-1").renewCount());
    }

    @Test
    void evictsLeaseWhenRenewalFailsOrExpired() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        var wd = new LeaseRenewalWatchdog(clock);
        wd.register("lock:job", Duration.ofSeconds(10), 0.5, () -> false);

        clock.advance(Duration.ofSeconds(6));
        assertEquals(0, wd.tick());
        assertFalse(wd.isHeld("lock:job"));
    }

    @Test
    void validatesTtlAndRenewRatio() {
        var wd = new LeaseRenewalWatchdog(Clock.systemUTC());
        assertThrows(IllegalArgumentException.class, () -> wd.register("k", Duration.ZERO, 0.5, () -> true));
        assertThrows(IllegalArgumentException.class, () -> wd.register("k", Duration.ofSeconds(5), 1.0, () -> true));
    }
}
