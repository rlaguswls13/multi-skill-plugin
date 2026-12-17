package com.msp.time.calbucket;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class SlidingCalendarBucketTest {

    @Test
    void resolvesDailyAndMonthlyBucketsWithTimezone() {
        Instant ts = Instant.parse("2026-03-15T16:30:00Z"); // 2026-03-16 01:30 KST
        var dayKst = SlidingCalendarBucket.bucketOf(ts, ZoneId.of("Asia/Seoul"), SlidingCalendarBucket.Granularity.DAILY);
        assertEquals("2026-03-16", dayKst.label());
        assertTrue(dayKst.contains(ts));

        var monthUtc = SlidingCalendarBucket.bucketOf(ts, ZoneOffset.UTC, SlidingCalendarBucket.Granularity.MONTHLY);
        assertEquals("2026-03", monthUtc.label());
    }

    @Test
    void generatesChronologicalRecentBuckets() {
        Instant now = Instant.parse("2026-03-15T12:15:00Z");
        var buckets = SlidingCalendarBucket.recentBuckets(now, ZoneOffset.UTC, SlidingCalendarBucket.Granularity.HOURLY, 3);
        assertEquals(3, buckets.size());
        assertEquals("2026-03-15T10", buckets.get(0).label());
        assertEquals("2026-03-15T12", buckets.get(2).label());
    }

    @Test
    void rejectsNonPositiveCount() {
        assertThrows(IllegalArgumentException.class,
                () -> SlidingCalendarBucket.recentBuckets(Instant.now(), ZoneOffset.UTC, SlidingCalendarBucket.Granularity.DAILY, 0));
    }
}
