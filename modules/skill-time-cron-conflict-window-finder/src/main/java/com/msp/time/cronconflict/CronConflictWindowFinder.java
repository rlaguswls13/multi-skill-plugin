package com.msp.time.cronconflict;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Pure Java 21 multi-job schedule collision and spike detector.
 *
 * <p>Identifies contiguous time windows where at least {@code minConcurrentJobs} distinct
 * scheduled jobs fire within a configurable {@code overlapRadius} duration using an
 * {@code O(N log N)} sorted two-pointer sliding window algorithm.
 */
public final class CronConflictWindowFinder {

    private CronConflictWindowFinder() {
    }

    /**
     * Detects all merged conflict windows where {@code >= minConcurrentJobs} distinct jobs
     * execute within {@code overlapRadius}.
     *
     * @param executions        list of scheduled job executions (unsorted allowed)
     * @param overlapRadius     maximum time gap between executions considered colliding ({@code >= 0})
     * @param minConcurrentJobs minimum number of distinct jobs required to flag a conflict ({@code >= 2})
     * @return chronologically ordered list of merged {@link ConflictWindow}s
     */
    public static List<ConflictWindow> findConflicts(
            List<ScheduledExecution> executions,
            Duration overlapRadius,
            int minConcurrentJobs
    ) {
        Objects.requireNonNull(executions, "executions must not be null");
        Objects.requireNonNull(overlapRadius, "overlapRadius must not be null");
        if (overlapRadius.isNegative()) {
            throw new IllegalArgumentException("overlapRadius must not be negative: " + overlapRadius);
        }
        if (minConcurrentJobs < 2) {
            throw new IllegalArgumentException("minConcurrentJobs must be >= 2, got: " + minConcurrentJobs);
        }
        if (executions.size() < minConcurrentJobs) {
            return List.of();
        }

        List<ScheduledExecution> sorted = new ArrayList<>(executions.size());
        for (ScheduledExecution e : executions) {
            sorted.add(Objects.requireNonNull(e, "executions must not contain null elements"));
        }
        Collections.sort(sorted);

        int n = sorted.size();
        Map<String, Integer> freq = new HashMap<>();
        List<RawSpan> rawSpans = new ArrayList<>();

        int right = 0;
        for (int left = 0; left < n; left++) {
            Instant leftTime = sorted.get(left).executionTime();
            while (right < n
                    && Duration.between(leftTime, sorted.get(right).executionTime()).compareTo(overlapRadius) <= 0) {
                freq.merge(sorted.get(right).jobId(), 1, Integer::sum);
                right++;
            }

            if (freq.size() >= minConcurrentJobs) {
                int spanEndIdx = right - 1;
                rawSpans.add(new RawSpan(left, spanEndIdx, freq.size(), leftTime));
            }

            String leftJob = sorted.get(left).jobId();
            freq.computeIfPresent(leftJob, (k, v) -> v > 1 ? v - 1 : null);
        }

        if (rawSpans.isEmpty()) {
            return List.of();
        }

        List<ConflictWindow> merged = new ArrayList<>();
        RawSpan current = rawSpans.get(0);
        int curStartIdx = current.startIdx();
        int curEndIdx = current.endIdx();
        int curPeak = current.peakConcurrency();
        Instant curPeakTime = current.peakTime();

        for (int i = 1; i < rawSpans.size(); i++) {
            RawSpan next = rawSpans.get(i);
            if (next.startIdx() <= curEndIdx) {
                curEndIdx = Math.max(curEndIdx, next.endIdx());
                if (next.peakConcurrency() > curPeak) {
                    curPeak = next.peakConcurrency();
                    curPeakTime = next.peakTime();
                }
            } else {
                merged.add(buildWindow(sorted, curStartIdx, curEndIdx, curPeak, curPeakTime));
                curStartIdx = next.startIdx();
                curEndIdx = next.endIdx();
                curPeak = next.peakConcurrency();
                curPeakTime = next.peakTime();
            }
        }
        merged.add(buildWindow(sorted, curStartIdx, curEndIdx, curPeak, curPeakTime));

        return List.copyOf(merged);
    }

    /**
     * Convenience overload accepting a map of {@code jobId -> list of execution instants}.
     */
    public static List<ConflictWindow> findConflictsFromJobMap(
            Map<String, List<Instant>> jobSchedules,
            Duration overlapRadius,
            int minConcurrentJobs
    ) {
        Objects.requireNonNull(jobSchedules, "jobSchedules must not be null");
        List<ScheduledExecution> flattened = new ArrayList<>();
        for (Map.Entry<String, List<Instant>> entry : jobSchedules.entrySet()) {
            String jobId = entry.getKey();
            List<Instant> times = Objects.requireNonNull(entry.getValue(), "execution list must not be null");
            for (Instant time : times) {
                flattened.add(new ScheduledExecution(jobId, time));
            }
        }
        return findConflicts(flattened, overlapRadius, minConcurrentJobs);
    }

    /**
     * Finds the single worst conflict window (highest {@code peakConcurrency}, then highest {@code executionCount},
     * then earliest {@code windowStart}).
     */
    public static Optional<ConflictWindow> findWorstConflict(
            List<ScheduledExecution> executions,
            Duration overlapRadius,
            int minConcurrentJobs
    ) {
        return findConflicts(executions, overlapRadius, minConcurrentJobs).stream()
                .max(Comparator.comparingInt(ConflictWindow::peakConcurrency)
                        .thenComparingInt(ConflictWindow::executionCount)
                        .thenComparing(ConflictWindow::windowStart, Comparator.reverseOrder()));
    }

    private static ConflictWindow buildWindow(
            List<ScheduledExecution> sorted,
            int startIdx,
            int endIdx,
            int peakConcurrency,
            Instant peakTime
    ) {
        Set<String> jobIds = new LinkedHashSet<>();
        for (int i = startIdx; i <= endIdx; i++) {
            jobIds.add(sorted.get(i).jobId());
        }
        return new ConflictWindow(
                sorted.get(startIdx).executionTime(),
                sorted.get(endIdx).executionTime(),
                jobIds,
                endIdx - startIdx + 1,
                peakConcurrency,
                peakTime
        );
    }

    private record RawSpan(int startIdx, int endIdx, int peakConcurrency, Instant peakTime) {
    }
}
