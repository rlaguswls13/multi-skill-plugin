package com.msp.cloud.hpasim;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Kubernetes Horizontal Pod Autoscaler (HPA) simulator computing desired replicas via
 * {@code ceil(currentReplicas * currentUtilization / targetUtilization)} with tolerance deadband,
 * min/max clamping, and scale-up/scale-down cooldown stabilization.
 */
public final class AutoscalerHpaSimulator {

    public record HpaPolicy(
            int minReplicas,
            int maxReplicas,
            double targetUtilization,
            double tolerance,
            Duration scaleUpCooldown,
            Duration scaleDownCooldown) {
        public HpaPolicy {
            if (minReplicas <= 0 || maxReplicas < minReplicas || targetUtilization <= 0.0) {
                throw new IllegalArgumentException("Invalid HPA replica bounds or targetUtilization");
            }
            Objects.requireNonNull(scaleUpCooldown, "scaleUpCooldown cannot be null");
            Objects.requireNonNull(scaleDownCooldown, "scaleDownCooldown cannot be null");
        }
    }

    public record ScaleDecision(int desiredReplicas, boolean changed, String reason) {}

    private final HpaPolicy policy;
    private int currentReplicas;
    private Instant lastScaleUpAt = Instant.EPOCH;
    private Instant lastScaleDownAt = Instant.EPOCH;

    public AutoscalerHpaSimulator(HpaPolicy policy, int initialReplicas) {
        this.policy = Objects.requireNonNull(policy, "policy cannot be null");
        this.currentReplicas = Math.max(policy.minReplicas(), Math.min(policy.maxReplicas(), initialReplicas));
    }

    public synchronized ScaleDecision evaluate(double currentUtilization, Instant now) {
        Objects.requireNonNull(now, "now cannot be null");
        double ratio = currentUtilization / policy.targetUtilization();
        if (Math.abs(1.0 - ratio) <= policy.tolerance()) {
            return new ScaleDecision(currentReplicas, false, "WITHIN_TOLERANCE");
        }
        int rawDesired = (int) Math.ceil(currentReplicas * ratio);
        int clamped = Math.max(policy.minReplicas(), Math.min(policy.maxReplicas(), rawDesired));

        if (clamped > currentReplicas) {
            if (!lastScaleUpAt.equals(Instant.EPOCH)
                    && Duration.between(lastScaleUpAt, now).compareTo(policy.scaleUpCooldown()) < 0) {
                return new ScaleDecision(currentReplicas, false, "SCALE_UP_COOLDOWN");
            }
            currentReplicas = clamped;
            lastScaleUpAt = now;
            return new ScaleDecision(currentReplicas, true, "SCALED_UP");
        } else if (clamped < currentReplicas) {
            if (!lastScaleDownAt.equals(Instant.EPOCH)
                    && Duration.between(lastScaleDownAt, now).compareTo(policy.scaleDownCooldown()) < 0) {
                return new ScaleDecision(currentReplicas, false, "SCALE_DOWN_COOLDOWN");
            }
            currentReplicas = clamped;
            lastScaleDownAt = now;
            return new ScaleDecision(currentReplicas, true, "SCALED_DOWN");
        }
        return new ScaleDecision(currentReplicas, false, "AT_BOUNDARY");
    }

    public synchronized int currentReplicas() {
        return currentReplicas;
    }
}
