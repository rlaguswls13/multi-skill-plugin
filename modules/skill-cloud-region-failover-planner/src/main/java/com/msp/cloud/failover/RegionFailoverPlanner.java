package com.msp.cloud.failover;

import java.util.Objects;

/**
 * Pure Java 21 health-score Primary <-> DR automated region failover decision engine.
 */
public final class RegionFailoverPlanner {

    public enum Action { STAY_PRIMARY, FAILOVER_TO_DR, DEGRADED_HOLD }

    public record RegionHealth(String regionId, double healthScore, long replicationLagSeconds) {
    }

    public record FailoverPolicy(double minPrimaryHealth, double minDrHealth, long maxAcceptableRpoSeconds) {
    }

    public record FailoverDecision(Action action, String activeRegion, String reason) {
    }

    private RegionFailoverPlanner() {
    }

    public static FailoverDecision evaluate(RegionHealth primary, RegionHealth dr, FailoverPolicy policy) {
        Objects.requireNonNull(primary, "primary must not be null");
        Objects.requireNonNull(dr, "dr must not be null");
        Objects.requireNonNull(policy, "policy must not be null");

        if (primary.healthScore() >= policy.minPrimaryHealth()) {
            return new FailoverDecision(Action.STAY_PRIMARY, primary.regionId(), "Primary region healthy");
        }
        if (dr.healthScore() < policy.minDrHealth()) {
            return new FailoverDecision(Action.DEGRADED_HOLD, primary.regionId(), "DR region also below health threshold");
        }
        if (dr.replicationLagSeconds() > policy.maxAcceptableRpoSeconds()) {
            return new FailoverDecision(Action.DEGRADED_HOLD, primary.regionId(), "DR replication lag exceeds RPO limit");
        }
        return new FailoverDecision(Action.FAILOVER_TO_DR, dr.regionId(),
                "Primary degraded (" + primary.healthScore() + "); DR healthy with lag " + dr.replicationLagSeconds() + "s");
    }
}
