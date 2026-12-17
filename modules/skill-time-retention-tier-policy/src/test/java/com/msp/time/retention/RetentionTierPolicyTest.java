package com.msp.time.retention;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RetentionTierPolicyTest {

    @Test
    void keepsNewestPerDailyBucketAndPrunesOlderDuplicates() {
        var policy = new RetentionTierPolicy(2, 0, 0, ZoneOffset.UTC);
        var snaps = List.of(
                new RetentionTierPolicy.Snapshot("d3-am", Instant.parse("2026-01-03T06:00:00Z")),
                new RetentionTierPolicy.Snapshot("d3-pm", Instant.parse("2026-01-03T18:00:00Z")),
                new RetentionTierPolicy.Snapshot("d2", Instant.parse("2026-01-02T12:00:00Z")),
                new RetentionTierPolicy.Snapshot("d1", Instant.parse("2026-01-01T12:00:00Z"))
        );
        var decision = policy.evaluate(snaps);
        assertEquals(List.of("d3-pm", "d2"), decision.keep().stream().map(RetentionTierPolicy.Snapshot::id).toList());
        assertEquals(2, decision.prune().size());
    }

    @Test
    void combinesDailyWeeklyAndMonthlyTiers() {
        var policy = new RetentionTierPolicy(1, 1, 2, ZoneOffset.UTC);
        var snaps = List.of(
                new RetentionTierPolicy.Snapshot("mar", Instant.parse("2026-03-10T00:00:00Z")),
                new RetentionTierPolicy.Snapshot("feb", Instant.parse("2026-02-10T00:00:00Z")),
                new RetentionTierPolicy.Snapshot("jan", Instant.parse("2026-01-10T00:00:00Z"))
        );
        var decision = policy.evaluate(snaps);
        assertEquals(2, decision.keep().size());
        assertEquals(1, decision.prune().size());
    }

    @Test
    void rejectsNegativeCounts() {
        assertThrows(IllegalArgumentException.class, () -> new RetentionTierPolicy(-1, 0, 0, ZoneOffset.UTC));
    }
}
