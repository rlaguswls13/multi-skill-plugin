package com.msp.prob.decaybloom;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class TimeDecayingBloomFilterTest {

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant start) {
            this.current = start;
        }

        void advance(Duration delta) {
            this.current = this.current.plus(delta);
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
            return current;
        }
    }

    @Test
    void retainsRecentlyInsertedItemsWithZeroFalseNegatives() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        TimeDecayingBloomFilter filter = TimeDecayingBloomFilter.create(
                4, Duration.ofSeconds(10), 1_000, 0.01, clock);

        for (int i = 0; i < 500; i++) {
            filter.add("event-" + i);
        }
        for (int i = 0; i < 500; i++) {
            assertTrue(filter.mightContain("event-" + i));
        }
        assertEquals(Duration.ofSeconds(40), filter.windowDuration());
    }

    @Test
    void expiresElementsAutomaticallyAfterFullWindowRotation() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        TimeDecayingBloomFilter filter = TimeDecayingBloomFilter.create(
                4, Duration.ofSeconds(10), 500, 0.01, clock);

        filter.add("ephemeral-token");
        assertTrue(filter.mightContain("ephemeral-token"));

        // Advance 3 buckets (30s): still in 4-bucket window
        clock.advance(Duration.ofSeconds(30));
        assertTrue(filter.mightContain("ephemeral-token"));

        // Advance 1 more bucket (total 40s = 4 buckets): bucket 0 is rotated out and cleared
        clock.advance(Duration.ofSeconds(10));
        assertFalse(filter.mightContain("ephemeral-token"));
    }

    @Test
    void rotatesBucketsIncrementallyPreservingNewerItems() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        TimeDecayingBloomFilter filter = TimeDecayingBloomFilter.create(
                3, Duration.ofMinutes(1), 200, 0.01, clock);

        filter.add("minute-0");
        clock.advance(Duration.ofMinutes(1));
        filter.add("minute-1");
        clock.advance(Duration.ofMinutes(1));
        filter.add("minute-2");

        // All three are still active in the 3-bucket ring
        assertTrue(filter.mightContain("minute-0"));
        assertTrue(filter.mightContain("minute-1"));
        assertTrue(filter.mightContain("minute-2"));

        // Advance 1 minute -> minute-0 expires, minute-1 and minute-2 remain
        clock.advance(Duration.ofMinutes(1));
        assertFalse(filter.mightContain("minute-0"));
        assertTrue(filter.mightContain("minute-1"));
        assertTrue(filter.mightContain("minute-2"));

        // Advance 1 more minute -> minute-1 expires, minute-2 remains
        clock.advance(Duration.ofMinutes(1));
        assertFalse(filter.mightContain("minute-1"));
        assertTrue(filter.mightContain("minute-2"));
    }

    @Test
    void handlesLargeTimeJumpAndClearCleanly() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        TimeDecayingBloomFilter filter = TimeDecayingBloomFilter.create(
                5, Duration.ofSeconds(5), 200, 0.01, clock);

        filter.add("old-ip");
        clock.advance(Duration.ofHours(24));
        int cleared = filter.rotateIfNeeded();
        assertEquals(5, cleared);
        assertFalse(filter.mightContain("old-ip"));

        filter.add("fresh-ip");
        assertTrue(filter.mightContain("fresh-ip"));
        filter.clear();
        assertFalse(filter.mightContain("fresh-ip"));
    }

    @Test
    void respectsOverallFalsePositiveRateAcrossActiveBuckets() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        TimeDecayingBloomFilter filter = TimeDecayingBloomFilter.create(
                4, Duration.ofSeconds(10), 500, 0.01, clock);

        for (int b = 0; b < 4; b++) {
            for (int i = 0; i < 500; i++) {
                filter.add("b" + b + "-item-" + i);
            }
            if (b < 3) {
                clock.advance(Duration.ofSeconds(10));
            }
        }

        int probes = 20_000;
        int fp = 0;
        for (int i = 0; i < probes; i++) {
            if (filter.mightContain("unseen-" + i)) {
                fp++;
            }
        }
        double empiricalFpr = (double) fp / probes;
        assertTrue(empiricalFpr < 0.025, "Expected overall FPR near 1%, got " + empiricalFpr);
    }

    @Test
    void rejectsInvalidConfigurationAndNullInputs() {
        Clock clock = Clock.systemUTC();
        assertThrows(IllegalArgumentException.class,
                () -> TimeDecayingBloomFilter.create(1, Duration.ofSeconds(5), 100, 0.01, clock));
        assertThrows(IllegalArgumentException.class,
                () -> TimeDecayingBloomFilter.create(4, Duration.ZERO, 100, 0.01, clock));
        assertThrows(IllegalArgumentException.class,
                () -> TimeDecayingBloomFilter.create(4, Duration.ofSeconds(5), 0, 0.01, clock));
        assertThrows(IllegalArgumentException.class,
                () -> TimeDecayingBloomFilter.create(4, Duration.ofSeconds(5), 100, 1.0, clock));
        assertThrows(NullPointerException.class,
                () -> TimeDecayingBloomFilter.create(4, Duration.ofSeconds(5), 100, 0.01, null));

        TimeDecayingBloomFilter filter = TimeDecayingBloomFilter.create(3, Duration.ofSeconds(5), 100, 0.01, clock);
        assertThrows(NullPointerException.class, () -> filter.add(null));
        assertThrows(NullPointerException.class, () -> filter.mightContain(null));
    }
}
