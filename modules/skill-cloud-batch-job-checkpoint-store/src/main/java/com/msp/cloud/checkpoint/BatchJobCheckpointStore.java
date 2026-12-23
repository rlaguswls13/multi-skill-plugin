package com.msp.cloud.checkpoint;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure Java 21 resumable batch job last-offset monotonic checkpoint store.
 */
public final class BatchJobCheckpointStore {

    public record Checkpoint(String jobId, long offset, String cursorToken, Instant updatedAt) {
    }

    private final Clock clock;
    private final Map<String, Checkpoint> store = new ConcurrentHashMap<>();

    public BatchJobCheckpointStore(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public Checkpoint save(String jobId, long offset, String cursorToken) {
        Objects.requireNonNull(jobId, "jobId must not be null");
        if (offset < 0) {
            throw new IllegalArgumentException("offset must be non-negative");
        }
        Checkpoint cp = new Checkpoint(jobId, offset, cursorToken, clock.instant());
        store.put(jobId, cp);
        return cp;
    }

    /** Atomically advances checkpoint only if newOffset > existing offset (monotonic progress). */
    public boolean advanceIfGreater(String jobId, long newOffset, String cursorToken) {
        Objects.requireNonNull(jobId, "jobId must not be null");
        final boolean[] advanced = {false};
        store.compute(jobId, (k, existing) -> {
            if (existing == null || newOffset > existing.offset()) {
                advanced[0] = true;
                return new Checkpoint(jobId, newOffset, cursorToken, clock.instant());
            }
            return existing;
        });
        return advanced[0];
    }

    public Optional<Checkpoint> load(String jobId) {
        return Optional.ofNullable(store.get(jobId));
    }

    public void reset(String jobId) {
        store.remove(jobId);
    }
}
