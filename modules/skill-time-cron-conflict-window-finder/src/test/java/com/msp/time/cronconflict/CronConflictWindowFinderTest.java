package com.msp.time.cronconflict;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CronConflictWindowFinderTest {

    private static final Instant BASE = Instant.parse("2026-06-01T00:00:00Z");

    @Test
    void exactSimultaneousFiringDetectsSingleConflictWindow() {
        List<ScheduledExecution> events = List.of(
                new ScheduledExecution("billing-job", BASE),
                new ScheduledExecution("report-job", BASE),
                new ScheduledExecution("cleanup-job", BASE)
        );

        List<ConflictWindow> conflicts = CronConflictWindowFinder.findConflicts(events, Duration.ZERO, 3);
        assertEquals(1, conflicts.size());
        ConflictWindow w = conflicts.get(0);
        assertEquals(BASE, w.windowStart());
        assertEquals(BASE, w.windowEnd());
        assertEquals(Set.of("billing-job", "report-job", "cleanup-job"), w.jobIds());
        assertEquals(3, w.executionCount());
        assertEquals(3, w.peakConcurrency());
        assertEquals(Duration.ZERO, w.span());
    }

    @Test
    void overlapRadiusControlsCollisionDetection() {
        List<ScheduledExecution> events = List.of(
                new ScheduledExecution("job-a", BASE),
                new ScheduledExecution("job-b", BASE.plusSeconds(120)),
                new ScheduledExecution("job-c", BASE.plusSeconds(240))
        );

        // Within 5m radius -> 1 conflict
        List<ConflictWindow> within5m = CronConflictWindowFinder.findConflicts(events, Duration.ofMinutes(5), 3);
        assertEquals(1, within5m.size());
        assertEquals(Duration.ofMinutes(4), within5m.get(0).span());

        // Within 1m radius -> no conflict of 3 jobs
        List<ConflictWindow> within1m = CronConflictWindowFinder.findConflicts(events, Duration.ofMinutes(1), 3);
        assertTrue(within1m.isEmpty());
    }

    @Test
    void multipleSeparateSpikeWindowsAreReturnedChronologically() {
        Instant noon = BASE.plus(Duration.ofHours(12));
        List<ScheduledExecution> events = List.of(
                new ScheduledExecution("job-noon-1", noon),
                new ScheduledExecution("job-noon-2", noon.plusSeconds(30)),
                new ScheduledExecution("job-mid-1", BASE),
                new ScheduledExecution("job-mid-2", BASE.plusSeconds(60)),
                new ScheduledExecution("job-isolated", BASE.plus(Duration.ofHours(6)))
        );

        List<ConflictWindow> conflicts = CronConflictWindowFinder.findConflicts(events, Duration.ofMinutes(2), 2);
        assertEquals(2, conflicts.size());
        assertEquals(BASE, conflicts.get(0).windowStart());
        assertEquals(noon, conflicts.get(1).windowStart());
    }

    @Test
    void sameJobFiringMultipleTimesDoesNotFalselyTriggerDistinctJobThreshold() {
        List<ScheduledExecution> events = List.of(
                new ScheduledExecution("poller", BASE),
                new ScheduledExecution("poller", BASE.plusSeconds(10)),
                new ScheduledExecution("poller", BASE.plusSeconds(20)),
                new ScheduledExecution("metrics", BASE.plusSeconds(25))
        );

        // Only 2 distinct jobs ("poller", "metrics"), so K=3 must NOT trigger
        assertTrue(CronConflictWindowFinder.findConflicts(events, Duration.ofMinutes(1), 3).isEmpty());

        // K=2 triggers with executionCount=4, peakConcurrency=2
        List<ConflictWindow> k2 = CronConflictWindowFinder.findConflicts(events, Duration.ofMinutes(1), 2);
        assertEquals(1, k2.size());
        assertEquals(4, k2.get(0).executionCount());
        assertEquals(2, k2.get(0).peakConcurrency());
    }

    @Test
    void jobMapOverloadAndWorstConflictFinder() {
        Instant spike2 = BASE.plus(Duration.ofHours(3));
        Map<String, List<Instant>> jobMap = Map.of(
                "etl-1", List.of(BASE, spike2),
                "etl-2", List.of(BASE.plusSeconds(30), spike2.plusSeconds(10)),
                "etl-3", List.of(spike2.plusSeconds(20)),
                "etl-4", List.of(spike2.plusSeconds(40))
        );

        List<ConflictWindow> windows = CronConflictWindowFinder.findConflictsFromJobMap(jobMap, Duration.ofMinutes(2), 2);
        assertEquals(2, windows.size());

        List<ScheduledExecution> all = List.of(
                new ScheduledExecution("etl-1", BASE),
                new ScheduledExecution("etl-2", BASE.plusSeconds(30)),
                new ScheduledExecution("etl-1", spike2),
                new ScheduledExecution("etl-2", spike2.plusSeconds(10)),
                new ScheduledExecution("etl-3", spike2.plusSeconds(20)),
                new ScheduledExecution("etl-4", spike2.plusSeconds(40))
        );
        Optional<ConflictWindow> worst = CronConflictWindowFinder.findWorstConflict(all, Duration.ofMinutes(2), 2);
        assertTrue(worst.isPresent());
        assertEquals(4, worst.get().peakConcurrency());
        assertEquals(spike2, worst.get().windowStart());
    }

    @Test
    void invalidArgumentsAreRejected() {
        assertTrue(CronConflictWindowFinder.findConflicts(List.of(), Duration.ofMinutes(5), 2).isEmpty());
        assertThrows(IllegalArgumentException.class,
                () -> CronConflictWindowFinder.findConflicts(List.of(), Duration.ofSeconds(-1), 2));
        assertThrows(IllegalArgumentException.class,
                () -> CronConflictWindowFinder.findConflicts(List.of(), Duration.ofMinutes(1), 1));
        assertThrows(IllegalArgumentException.class,
                () -> new ScheduledExecution("  ", BASE));
    }
}
