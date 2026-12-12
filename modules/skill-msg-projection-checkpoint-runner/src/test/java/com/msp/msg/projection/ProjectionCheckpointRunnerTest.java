package com.msp.msg.projection;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class ProjectionCheckpointRunnerTest {

    private static EventSource listSource(List<ProjectedEvent> log) {
        return (fromSeq, limit) -> log.stream()
                .filter(e -> e.globalSequence() >= fromSeq)
                .limit(limit)
                .toList();
    }

    @Test
    void initialCatchUpProcessesAllBatchesAndPersistsCheckpoint() {
        List<ProjectedEvent> log = List.of(
                new ProjectedEvent(1, "ord-1", "Created", "100"),
                new ProjectedEvent(2, "ord-1", "Paid", "100"),
                new ProjectedEvent(3, "ord-2", "Created", "200"),
                new ProjectedEvent(4, "ord-2", "Paid", "200"),
                new ProjectedEvent(5, "ord-2", "Shipped", "200")
        );

        ProjectionCheckpointRunner runner = new ProjectionCheckpointRunner(2);
        List<Long> seen = new ArrayList<>();

        ProjectionRunResult result = runner.catchUp("order-summary", listSource(log), e -> seen.add(e.globalSequence()));

        assertEquals(0L, result.startSequence());
        assertEquals(5L, result.endSequence());
        assertEquals(5L, result.eventsProcessed());
        assertEquals(3, result.batchesExecuted());
        assertFalse(result.resetPerformed());
        assertEquals(List.of(1L, 2L, 3L, 4L, 5L), seen);
        assertEquals(5L, runner.currentCheckpoint("order-summary"));
    }

    @Test
    void incrementalCatchUpResumesStrictlyAfterPersistedCheckpoint() {
        List<ProjectedEvent> log = new ArrayList<>(List.of(
                new ProjectedEvent(1, "s1", "A", "1"),
                new ProjectedEvent(2, "s1", "B", "2")
        ));

        ProjectionCheckpointRunner runner = new ProjectionCheckpointRunner(10);
        List<String> readModel = new ArrayList<>();
        EventSource source = listSource(log);

        ProjectionRunResult r1 = runner.catchUp("p1", source, e -> readModel.add(e.eventType()));
        assertEquals(2L, r1.eventsProcessed());

        // No new events -> 0 processed
        ProjectionRunResult r2 = runner.catchUp("p1", source, e -> readModel.add(e.eventType()));
        assertEquals(0L, r2.eventsProcessed());
        assertEquals(2L, r2.endSequence());

        // Append new event and resume
        log.add(new ProjectedEvent(3, "s1", "C", "3"));
        ProjectionRunResult r3 = runner.catchUp("p1", source, e -> readModel.add(e.eventType()));
        assertEquals(2L, r3.startSequence());
        assertEquals(3L, r3.endSequence());
        assertEquals(1L, r3.eventsProcessed());
        assertEquals(List.of("A", "B", "C"), readModel);
    }

    @Test
    void multipleProjectionsTrackIsolatedCheckpoints() {
        List<ProjectedEvent> log = new ArrayList<>(List.of(
                new ProjectedEvent(1, "s1", "E1", "{}"),
                new ProjectedEvent(2, "s1", "E2", "{}")
        ));
        ProjectionCheckpointRunner runner = new ProjectionCheckpointRunner();
        EventSource source = listSource(log);

        runner.catchUp("proj-alpha", source, e -> {});
        log.add(new ProjectedEvent(3, "s1", "E3", "{}"));
        runner.catchUp("proj-beta", source, e -> {});

        assertEquals(2L, runner.currentCheckpoint("proj-alpha"));
        assertEquals(3L, runner.currentCheckpoint("proj-beta"));
        assertEquals(2, runner.checkpointStore().allCheckpoints().size());
    }

    @Test
    void midBatchFailurePreservesLastSuccessfulCheckpointForSafeResume() {
        List<ProjectedEvent> log = List.of(
                new ProjectedEvent(1, "s1", "E1", "ok"),
                new ProjectedEvent(2, "s1", "E2", "ok"),
                new ProjectedEvent(3, "s1", "E3", "transient-fail"),
                new ProjectedEvent(4, "s1", "E4", "ok")
        );
        ProjectionCheckpointRunner runner = new ProjectionCheckpointRunner(10);
        List<Long> processed = new ArrayList<>();
        AtomicBoolean failThird = new AtomicBoolean(true);

        assertThrows(IllegalStateException.class, () ->
                runner.catchUp("billing-view", listSource(log), e -> {
                    if (e.globalSequence() == 3L && failThird.get()) {
                        throw new IllegalStateException("DB timeout");
                    }
                    processed.add(e.globalSequence());
                })
        );

        assertEquals(2L, runner.currentCheckpoint("billing-view"));
        assertEquals(List.of(1L, 2L), processed);

        // Retry after transient issue resolves
        failThird.set(false);
        ProjectionRunResult resumed = runner.catchUp("billing-view", listSource(log), e -> processed.add(e.globalSequence()));
        assertEquals(2L, resumed.startSequence());
        assertEquals(4L, resumed.endSequence());
        assertEquals(2L, resumed.eventsProcessed());
        assertEquals(List.of(1L, 2L, 3L, 4L), processed);
    }

    @Test
    void resetAndReplayClearsReadModelAndRebuildsFromSequenceOne() {
        List<ProjectedEvent> log = List.of(
                new ProjectedEvent(1, "s1", "Add", "10"),
                new ProjectedEvent(2, "s1", "Add", "20")
        );
        ProjectionCheckpointRunner runner = new ProjectionCheckpointRunner();
        List<Integer> readModel = new ArrayList<>();

        runner.catchUp("sum-view", listSource(log), e -> readModel.add(Integer.parseInt(e.payload())));
        assertEquals(List.of(10, 20), readModel);

        ProjectionRunResult replay = runner.resetAndReplay(
                "sum-view",
                listSource(log),
                e -> readModel.add(Integer.parseInt(e.payload())),
                readModel::clear
        );

        assertTrue(replay.resetPerformed());
        assertEquals(0L, replay.startSequence());
        assertEquals(2L, replay.endSequence());
        assertEquals(2L, replay.eventsProcessed());
        assertEquals(List.of(10, 20), readModel);
    }

    @Test
    void invalidInputsThrowExceptions() {
        ProjectionCheckpointRunner runner = new ProjectionCheckpointRunner();
        EventSource emptySource = (from, limit) -> List.of();

        assertThrows(IllegalArgumentException.class, () -> new ProjectionCheckpointRunner(0));
        assertThrows(NullPointerException.class, () -> new ProjectionCheckpointRunner(null, 10));
        assertThrows(IllegalArgumentException.class, () -> runner.catchUp(" ", emptySource, e -> {}));
        assertThrows(NullPointerException.class, () -> runner.catchUp("p1", null, e -> {}));
        assertThrows(NullPointerException.class, () -> runner.catchUp("p1", emptySource, null));
        assertThrows(IllegalArgumentException.class, () -> new ProjectedEvent(0, "s1", "T", "{}"));
    }
}
