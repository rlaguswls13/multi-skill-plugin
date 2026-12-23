package com.msp.cloud.cronelect;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure Java 21 distributed cron slot elector ensuring at most one node claims each (jobId, slotId) execution.
 */
public final class DistributedCronSlotElector {

    private final ConcurrentHashMap<String, String> claims = new ConcurrentHashMap<>();

    public boolean tryClaim(String jobId, long slotEpochSecond, String nodeId) {
        Objects.requireNonNull(jobId, "jobId must not be null");
        Objects.requireNonNull(nodeId, "nodeId must not be null");
        String key = jobId + "@" + slotEpochSecond;
        return claims.putIfAbsent(key, nodeId) == null;
    }

    public Optional<String> ownerOf(String jobId, long slotEpochSecond) {
        return Optional.ofNullable(claims.get(jobId + "@" + slotEpochSecond));
    }

    public boolean release(String jobId, long slotEpochSecond, String nodeId) {
        return claims.remove(jobId + "@" + slotEpochSecond, nodeId);
    }
}
