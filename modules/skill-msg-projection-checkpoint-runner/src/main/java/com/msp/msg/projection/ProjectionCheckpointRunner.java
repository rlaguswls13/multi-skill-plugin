package com.msp.msg.projection;

import java.util.List;
import java.util.Objects;

/**
 * Resumable event projection runner that persists the last processed global sequence checkpoint
 * per projection name, supporting incremental catch-up and full reset/replay.
 */
public final class ProjectionCheckpointRunner {

    public static final int DEFAULT_BATCH_SIZE = 100;

    private final CheckpointStore checkpointStore;
    private final int batchSize;

    public ProjectionCheckpointRunner() {
        this(new InMemoryCheckpointStore(), DEFAULT_BATCH_SIZE);
    }

    public ProjectionCheckpointRunner(int batchSize) {
        this(new InMemoryCheckpointStore(), batchSize);
    }

    public ProjectionCheckpointRunner(CheckpointStore checkpointStore, int batchSize) {
        this.checkpointStore = Objects.requireNonNull(checkpointStore, "checkpointStore must not be null");
        if (batchSize < 1) {
            throw new IllegalArgumentException("batchSize must be >= 1");
        }
        this.batchSize = batchSize;
    }

    /**
     * Incrementally catches up {@code projectionName} from its persisted checkpoint until
     * {@code source} returns no more events.
     *
     * <p>The checkpoint is persisted after each successfully handled event so that if
     * {@code handler} throws mid-batch, subsequent calls resume cleanly from the next event.
     */
    public ProjectionRunResult catchUp(String projectionName, EventSource source, ProjectionHandler handler) {
        return runInternal(projectionName, source, handler, false);
    }

    /**
     * Resets the checkpoint for {@code projectionName} to 0, invokes {@code onReset} (if non-null)
     * to clear read-model state, and replays all events from global sequence 1.
     */
    public ProjectionRunResult resetAndReplay(
            String projectionName,
            EventSource source,
            ProjectionHandler handler,
            Runnable onReset
    ) {
        validateInputs(projectionName, source, handler);
        checkpointStore.resetCheckpoint(projectionName);
        if (onReset != null) {
            onReset.run();
        }
        return runInternal(projectionName, source, handler, true);
    }

    /**
     * Resets the checkpoint for {@code projectionName} to 0 and replays all events from global sequence 1.
     */
    public ProjectionRunResult resetAndReplay(String projectionName, EventSource source, ProjectionHandler handler) {
        return resetAndReplay(projectionName, source, handler, null);
    }

    public long currentCheckpoint(String projectionName) {
        if (projectionName == null || projectionName.isBlank()) {
            throw new IllegalArgumentException("projectionName must not be blank");
        }
        return checkpointStore.loadCheckpoint(projectionName);
    }

    public CheckpointStore checkpointStore() {
        return checkpointStore;
    }

    private ProjectionRunResult runInternal(
            String projectionName,
            EventSource source,
            ProjectionHandler handler,
            boolean resetPerformed
    ) {
        validateInputs(projectionName, source, handler);

        long startSequence = checkpointStore.loadCheckpoint(projectionName);
        long currentSequence = startSequence;
        long eventsProcessed = 0L;
        int batchesExecuted = 0;

        while (true) {
            List<ProjectedEvent> batch = source.readFrom(currentSequence + 1L, batchSize);
            if (batch == null || batch.isEmpty()) {
                break;
            }
            batchesExecuted++;
            long batchStartSeq = currentSequence;
            for (ProjectedEvent event : batch) {
                Objects.requireNonNull(event, "event in batch must not be null");
                if (event.globalSequence() <= currentSequence) {
                    continue;
                }
                handler.handle(event);
                currentSequence = event.globalSequence();
                checkpointStore.saveCheckpoint(projectionName, currentSequence);
                eventsProcessed++;
            }
            if (currentSequence == batchStartSeq) {
                // Guard against misbehaving EventSource returning stale sequences repeatedly
                break;
            }
        }

        return new ProjectionRunResult(
                projectionName,
                startSequence,
                currentSequence,
                eventsProcessed,
                batchesExecuted,
                resetPerformed
        );
    }

    private static void validateInputs(String projectionName, EventSource source, ProjectionHandler handler) {
        if (projectionName == null || projectionName.isBlank()) {
            throw new IllegalArgumentException("projectionName must not be blank");
        }
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(handler, "handler must not be null");
    }
}
