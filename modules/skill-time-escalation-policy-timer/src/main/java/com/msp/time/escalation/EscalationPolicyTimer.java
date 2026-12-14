package com.msp.time.escalation;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Multi-tier incident escalation policy timer (L1 -> L2 -> L3) evaluating active tier by elapsed time (Pure Java 21).
 */
public final class EscalationPolicyTimer {

    public record EscalationTier(int level, String targetGroup, Duration escalateAfter) {
        public EscalationTier {
            if (level < 1) throw new IllegalArgumentException("level must be >= 1");
            Objects.requireNonNull(targetGroup, "targetGroup");
            Objects.requireNonNull(escalateAfter, "escalateAfter");
            if (escalateAfter.isNegative()) throw new IllegalArgumentException("escalateAfter must be >= 0");
        }
    }

    public record EscalationStatus(int currentLevel, String currentTarget, boolean acknowledged,
                                   Instant nextEscalationAt, boolean maxLevelReached) {
    }

    private final List<EscalationTier> tiers;

    public EscalationPolicyTimer(List<EscalationTier> tiers) {
        Objects.requireNonNull(tiers, "tiers");
        if (tiers.isEmpty()) throw new IllegalArgumentException("tiers must not be empty");
        this.tiers = List.copyOf(tiers);
    }

    public EscalationStatus evaluate(Instant triggeredAt, Instant acknowledgedAt, Instant now) {
        Objects.requireNonNull(triggeredAt, "triggeredAt");
        Objects.requireNonNull(now, "now");

        Instant effectiveNow = (acknowledgedAt != null && !acknowledgedAt.isAfter(now)) ? acknowledgedAt : now;
        boolean acked = acknowledgedAt != null && !acknowledgedAt.isAfter(now);

        Instant cursor = triggeredAt;
        for (int i = 0; i < tiers.size(); i++) {
            EscalationTier tier = tiers.get(i);
            Instant nextBoundary = cursor.plus(tier.escalateAfter());
            boolean isLast = (i == tiers.size() - 1);
            if (isLast || effectiveNow.isBefore(nextBoundary)) {
                return new EscalationStatus(
                        tier.level(),
                        tier.targetGroup(),
                        acked,
                        (acked || isLast) ? null : nextBoundary,
                        isLast
                );
            }
            cursor = nextBoundary;
        }
        EscalationTier last = tiers.get(tiers.size() - 1);
        return new EscalationStatus(last.level(), last.targetGroup(), acked, null, true);
    }
}
