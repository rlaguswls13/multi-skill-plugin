package com.msp.time.canarysched;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanaryRolloutSchedulerTest {

    @Test
    void advancesThroughProgressiveStagesByElapsedTime() {
        var sched = new CanaryRolloutScheduler(List.of(
                new CanaryRolloutScheduler.Stage(5, Duration.ofMinutes(10)),
                new CanaryRolloutScheduler.Stage(25, Duration.ofMinutes(20)),
                new CanaryRolloutScheduler.Stage(50, Duration.ofMinutes(30))
        ));
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        assertEquals(5, sched.evaluate(t0, t0.plusSeconds(60)).trafficPercent());
        assertEquals(25, sched.evaluate(t0, t0.plus(Duration.ofMinutes(15))).trafficPercent());
        assertEquals(50, sched.evaluate(t0, t0.plus(Duration.ofMinutes(40))).trafficPercent());
        var done = sched.evaluate(t0, t0.plus(Duration.ofMinutes(65)));
        assertTrue(done.completed());
        assertEquals(100, done.trafficPercent());
    }

    @Test
    void returnsZeroBeforeStartTime() {
        var sched = new CanaryRolloutScheduler(List.of(new CanaryRolloutScheduler.Stage(10, Duration.ofMinutes(5))));
        Instant t0 = Instant.parse("2026-12-01T01:00:00Z");
        var status = sched.evaluate(t0, t0.minusSeconds(10));
        assertFalse(status.completed());
        assertEquals(0, status.trafficPercent());
    }

    @Test
    void rejectsEmptyStagesOrInvalidPercent() {
        assertThrows(IllegalArgumentException.class, () -> new CanaryRolloutScheduler(List.of()));
        assertThrows(IllegalArgumentException.class, () -> new CanaryRolloutScheduler.Stage(101, Duration.ofMinutes(1)));
    }
}
