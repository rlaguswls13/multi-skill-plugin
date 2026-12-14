package com.msp.obs.k8shealth;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Kubernetes Liveness (/healthz) &amp; Readiness (/readyz) health probe registry (Pure Java 21).
 */
public final class ReadinessLivenessRegistry {

    public enum HealthStatus { UP, DOWN }

    public record CheckResult(HealthStatus status, String detail) {
        public static CheckResult up() { return new CheckResult(HealthStatus.UP, "OK"); }
        public static CheckResult up(String detail) { return new CheckResult(HealthStatus.UP, detail); }
        public static CheckResult down(String detail) { return new CheckResult(HealthStatus.DOWN, detail); }
    }

    public record ProbeReport(HealthStatus overallStatus, int httpStatusCode, Map<String, CheckResult> checks) {
        public boolean isHealthy() { return overallStatus == HealthStatus.UP; }
    }

    private final Map<String, Supplier<CheckResult>> livenessChecks = new LinkedHashMap<>();
    private final Map<String, Supplier<CheckResult>> readinessChecks = new LinkedHashMap<>();
    private volatile boolean draining = false;

    public synchronized ReadinessLivenessRegistry registerLiveness(String name, Supplier<CheckResult> check) {
        livenessChecks.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(check, "check"));
        return this;
    }

    public synchronized ReadinessLivenessRegistry registerReadiness(String name, Supplier<CheckResult> check) {
        readinessChecks.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(check, "check"));
        return this;
    }

    public void startDraining() {
        this.draining = true;
    }

    public void stopDraining() {
        this.draining = false;
    }

    public ProbeReport checkLiveness() {
        return evaluate(snapshot(livenessChecks), false);
    }

    public ProbeReport checkReadiness() {
        return evaluate(snapshot(readinessChecks), draining);
    }

    private synchronized Map<String, Supplier<CheckResult>> snapshot(Map<String, Supplier<CheckResult>> source) {
        return new LinkedHashMap<>(source);
    }

    private static ProbeReport evaluate(Map<String, Supplier<CheckResult>> checks, boolean drainingFlag) {
        Map<String, CheckResult> results = new LinkedHashMap<>();
        boolean allUp = true;
        if (drainingFlag) {
            results.put("traffic-drain", CheckResult.down("Instance is draining"));
            allUp = false;
        }
        for (Map.Entry<String, Supplier<CheckResult>> e : checks.entrySet()) {
            CheckResult res;
            try {
                res = Objects.requireNonNull(e.getValue().get(), "null result");
            } catch (Throwable t) {
                res = CheckResult.down(t.getClass().getSimpleName() + ": " + t.getMessage());
            }
            results.put(e.getKey(), res);
            if (res.status() != HealthStatus.UP) allUp = false;
        }
        HealthStatus overall = allUp ? HealthStatus.UP : HealthStatus.DOWN;
        return new ProbeReport(overall, allUp ? 200 : 503, Collections.unmodifiableMap(results));
    }
}
