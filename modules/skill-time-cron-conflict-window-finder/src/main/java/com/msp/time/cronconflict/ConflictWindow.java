package com.msp.time.cronconflict;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Detected collision/spike window where at least {@code K} distinct scheduled jobs fire
 * within the configured overlap radius.
 */
public record ConflictWindow(
        Instant windowStart,
        Instant windowEnd,
        Set<String> jobIds,
        int executionCount,
        int peakConcurrency,
        Instant peakTime
) {

    public ConflictWindow {
        Objects.requireNonNull(windowStart, "windowStart must not be null");
        Objects.requireNonNull(windowEnd, "windowEnd must not be null");
        Objects.requireNonNull(jobIds, "jobIds must not be null");
        Objects.requireNonNull(peakTime, "peakTime must not be null");
        jobIds = Collections.unmodifiableSet(new LinkedHashSet<>(jobIds));
    }

    /**
     * Returns the elapsed duration from {@code windowStart} to {@code windowEnd}.
     */
    public Duration span() {
        return Duration.between(windowStart, windowEnd);
    }
}
