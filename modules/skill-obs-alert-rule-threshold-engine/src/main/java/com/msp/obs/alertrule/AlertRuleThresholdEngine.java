package com.msp.obs.alertrule;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Evaluates metric threshold alert rules with Prometheus-style {@code INACTIVE -> PENDING -> FIRING}
 * sustained-duration ({@code forDuration}) transitions.
 */
public final class AlertRuleThresholdEngine {

    public enum Op { GT, GTE, LT, LTE }
    public enum AlertState { INACTIVE, PENDING, FIRING }

    public record AlertRule(String ruleId, Op op, double threshold, Duration forDuration) {
        public AlertRule {
            Objects.requireNonNull(ruleId, "ruleId");
            Objects.requireNonNull(op, "op");
            Objects.requireNonNull(forDuration, "forDuration");
        }

        public boolean matches(double value) {
            return switch (op) {
                case GT -> value > threshold;
                case GTE -> value >= threshold;
                case LT -> value < threshold;
                case LTE -> value <= threshold;
            };
        }
    }

    private final Map<String, Instant> pendingSince = new ConcurrentHashMap<>();

    public AlertState evaluate(AlertRule rule, double metricValue, Instant timestamp) {
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(timestamp, "timestamp");
        if (!rule.matches(metricValue)) {
            pendingSince.remove(rule.ruleId());
            return AlertState.INACTIVE;
        }
        Instant firstBreach = pendingSince.computeIfAbsent(rule.ruleId(), k -> timestamp);
        Duration elapsed = Duration.between(firstBreach, timestamp);
        return elapsed.compareTo(rule.forDuration()) >= 0 ? AlertState.FIRING : AlertState.PENDING;
    }
}
