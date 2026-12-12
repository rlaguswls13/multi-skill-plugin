package com.msp.time.cronconflict;

import java.time.Instant;
import java.util.Objects;

/**
 * Represents a single scheduled execution event for a job.
 */
public record ScheduledExecution(String jobId, Instant executionTime) implements Comparable<ScheduledExecution> {

    public ScheduledExecution {
        if (jobId == null || jobId.isBlank()) {
            throw new IllegalArgumentException("jobId must not be null or blank");
        }
        Objects.requireNonNull(executionTime, "executionTime must not be null");
    }

    @Override
    public int compareTo(ScheduledExecution other) {
        int cmp = this.executionTime.compareTo(other.executionTime);
        return cmp != 0 ? cmp : this.jobId.compareTo(other.jobId);
    }
}
