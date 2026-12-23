package com.msp.obs.deadman;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure Java 21 Dead-Man's Switch watchdog detecting missed batch/cron heartbeats.
 */
public final class HeartbeatDeadmanSwitch {

    public record JobStatus(String jobId, boolean alive, Duration sinceLastBeat, Duration maxInterval) {
    }

    private record Entry(Duration maxInterval, Instant lastBeat) {
    }

    private final Clock clock;
    private final Map<String, Entry> jobs = new ConcurrentHashMap<>();

    public HeartbeatDeadmanSwitch(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public void register(String jobId, Duration maxInterval) {
        Objects.requireNonNull(jobId, "jobId must not be null");
        if (maxInterval == null || maxInterval.isNegative() || maxInterval.isZero()) {
            throw new IllegalArgumentException("maxInterval must be positive");
        }
        jobs.put(jobId, new Entry(maxInterval, clock.instant()));
    }

    public void beat(String jobId) {
        Entry current = jobs.get(jobId);
        if (current == null) {
            throw new IllegalArgumentException("Unregistered job: " + jobId);
        }
        jobs.put(jobId, new Entry(current.maxInterval(), clock.instant()));
    }

    public List<JobStatus> evaluate() {
        Instant now = clock.instant();
        return jobs.entrySet().stream()
                .map(e -> {
                    Duration elapsed = Duration.between(e.getValue().lastBeat(), now);
                    boolean alive = elapsed.compareTo(e.getValue().maxInterval()) <= 0;
                    return new JobStatus(e.getKey(), alive, elapsed, e.getValue().maxInterval());
                })
                .toList();
    }

    public List<String> overdueJobs() {
        return evaluate().stream().filter(s -> !s.alive()).map(JobStatus::jobId).sorted().toList();
    }
}
