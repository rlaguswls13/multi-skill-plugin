package com.msp.msg.projection;

import java.util.Map;

/**
 * Persistence contract for storing the last processed global sequence per projection name.
 */
public interface CheckpointStore {

    /**
     * Returns the last processed global sequence for {@code projectionName}, or {@code 0L} if none.
     */
    long loadCheckpoint(String projectionName);

    /**
     * Persists the last processed global sequence for {@code projectionName}.
     */
    void saveCheckpoint(String projectionName, long globalSequence);

    /**
     * Resets the checkpoint for {@code projectionName} back to {@code 0L}.
     */
    void resetCheckpoint(String projectionName);

    /**
     * Returns an immutable snapshot of all tracked projection checkpoints.
     */
    Map<String, Long> allCheckpoints();
}
