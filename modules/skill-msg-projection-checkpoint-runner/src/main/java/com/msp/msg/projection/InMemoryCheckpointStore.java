package com.msp.msg.projection;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory {@link CheckpointStore}.
 */
public final class InMemoryCheckpointStore implements CheckpointStore {

    private final ConcurrentHashMap<String, Long> checkpoints = new ConcurrentHashMap<>();

    @Override
    public long loadCheckpoint(String projectionName) {
        validateName(projectionName);
        return checkpoints.getOrDefault(projectionName, 0L);
    }

    @Override
    public void saveCheckpoint(String projectionName, long globalSequence) {
        validateName(projectionName);
        if (globalSequence < 0L) {
            throw new IllegalArgumentException("globalSequence must be >= 0");
        }
        checkpoints.put(projectionName, globalSequence);
    }

    @Override
    public void resetCheckpoint(String projectionName) {
        validateName(projectionName);
        checkpoints.put(projectionName, 0L);
    }

    @Override
    public Map<String, Long> allCheckpoints() {
        return Map.copyOf(checkpoints);
    }

    private static void validateName(String projectionName) {
        if (projectionName == null || projectionName.isBlank()) {
            throw new IllegalArgumentException("projectionName must not be blank");
        }
    }
}
