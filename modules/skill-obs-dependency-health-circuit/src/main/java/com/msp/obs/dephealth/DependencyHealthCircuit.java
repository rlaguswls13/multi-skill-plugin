package com.msp.obs.dephealth;

import java.util.Objects;

/**
 * External dependency health state machine transitioning across HEALTHY / DEGRADED / UNHEALTHY
 * based on consecutive failure and recovery thresholds (Pure Java 21).
 */
public final class DependencyHealthCircuit {

    public enum DependencyState {
        HEALTHY, DEGRADED, UNHEALTHY
    }

    public record HealthSnapshot(String dependencyName, DependencyState state,
                                 int consecutiveFailures, int consecutiveSuccesses,
                                 long totalFailures, long totalSuccesses) {
    }

    private final String dependencyName;
    private final int degradedThreshold;
    private final int unhealthyThreshold;
    private final int recoverySuccessThreshold;

    private DependencyState state = DependencyState.HEALTHY;
    private int consecutiveFailures = 0;
    private int consecutiveSuccesses = 0;
    private long totalFailures = 0;
    private long totalSuccesses = 0;

    public DependencyHealthCircuit(String dependencyName, int degradedThreshold,
                                   int unhealthyThreshold, int recoverySuccessThreshold) {
        this.dependencyName = Objects.requireNonNull(dependencyName, "dependencyName");
        if (degradedThreshold < 1 || unhealthyThreshold < degradedThreshold || recoverySuccessThreshold < 1) {
            throw new IllegalArgumentException("Invalid thresholds");
        }
        this.degradedThreshold = degradedThreshold;
        this.unhealthyThreshold = unhealthyThreshold;
        this.recoverySuccessThreshold = recoverySuccessThreshold;
    }

    public synchronized DependencyState recordSuccess() {
        totalSuccesses++;
        consecutiveFailures = 0;
        consecutiveSuccesses++;
        if (state != DependencyState.HEALTHY && consecutiveSuccesses >= recoverySuccessThreshold) {
            state = DependencyState.HEALTHY;
        }
        return state;
    }

    public synchronized DependencyState recordFailure() {
        totalFailures++;
        consecutiveSuccesses = 0;
        consecutiveFailures++;
        if (consecutiveFailures >= unhealthyThreshold) {
            state = DependencyState.UNHEALTHY;
        } else if (state == DependencyState.HEALTHY && consecutiveFailures >= degradedThreshold) {
            state = DependencyState.DEGRADED;
        }
        return state;
    }

    public synchronized HealthSnapshot snapshot() {
        return new HealthSnapshot(dependencyName, state, consecutiveFailures, consecutiveSuccesses,
                totalFailures, totalSuccesses);
    }
}
