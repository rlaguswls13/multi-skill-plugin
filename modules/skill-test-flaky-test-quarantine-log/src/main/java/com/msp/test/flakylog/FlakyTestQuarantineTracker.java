package com.msp.test.flakylog;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Tracks historical pass/fail outcomes per test ID, computes flake rates (pass-fail flip ratio),
 * and recommends tests for quarantine when flakiness exceeds configured thresholds.
 */
public final class FlakyTestQuarantineTracker {

    public record TestHealth(String testId, int totalRuns, int failures, int flips, double flakeRate, boolean quarantined) {}

    private final double quarantineFlakeThreshold;
    private final int minRuns;
    private final Map<String, List<Boolean>> history = new LinkedHashMap<>();

    public FlakyTestQuarantineTracker(double quarantineFlakeThreshold, int minRuns) {
        if (quarantineFlakeThreshold <= 0.0 || quarantineFlakeThreshold > 1.0 || minRuns < 2) {
            throw new IllegalArgumentException("Invalid quarantine thresholds");
        }
        this.quarantineFlakeThreshold = quarantineFlakeThreshold;
        this.minRuns = minRuns;
    }

    public synchronized void recordOutcome(String testId, boolean passed) {
        Objects.requireNonNull(testId, "testId");
        history.computeIfAbsent(testId, k -> new ArrayList<>()).add(passed);
    }

    public synchronized TestHealth evaluate(String testId) {
        List<Boolean> runs = history.getOrDefault(testId, List.of());
        int total = runs.size();
        int failures = 0;
        int flips = 0;
        for (int i = 0; i < total; i++) {
            if (!runs.get(i)) failures++;
            if (i > 0 && !runs.get(i).equals(runs.get(i - 1))) flips++;
        }
        double flakeRate = total <= 1 ? 0.0 : (double) flips / (total - 1);
        boolean quarantined = total >= minRuns && flips > 0 && flakeRate >= quarantineFlakeThreshold;
        return new TestHealth(testId, total, failures, flips, flakeRate, quarantined);
    }

    public synchronized List<TestHealth> quarantinedTests() {
        List<TestHealth> out = new ArrayList<>();
        for (String id : history.keySet()) {
            TestHealth h = evaluate(id);
            if (h.quarantined()) out.add(h);
        }
        return out;
    }
}
