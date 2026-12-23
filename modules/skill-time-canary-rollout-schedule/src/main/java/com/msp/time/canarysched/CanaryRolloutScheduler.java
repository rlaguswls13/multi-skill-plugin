package com.msp.time.canarysched;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Evaluates time-based progressive canary rollout stages to determine current traffic percentage,
 * active stage index, and next promotion timestamp.
 */
public final class CanaryRolloutScheduler {

    public record Stage(int trafficPercent, Duration holdDuration) {
        public Stage {
            if (trafficPercent < 0 || trafficPercent > 100) {
                throw new IllegalArgumentException("trafficPercent must be in [0, 100]");
            }
            Objects.requireNonNull(holdDuration, "holdDuration must not be null");
        }
    }

    public record RolloutStatus(int stageIndex, int trafficPercent, boolean completed, Instant nextPromotionAt) {}

    private final List<Stage> stages;

    public CanaryRolloutScheduler(List<Stage> stages) {
        Objects.requireNonNull(stages, "stages must not be null");
        if (stages.isEmpty()) {
            throw new IllegalArgumentException("stages must not be empty");
        }
        this.stages = List.copyOf(stages);
    }

    public RolloutStatus evaluate(Instant startedAt, Instant now) {
        Objects.requireNonNull(startedAt, "startedAt must not be null");
        Objects.requireNonNull(now, "now must not be null");
        if (now.isBefore(startedAt)) {
            return new RolloutStatus(-1, 0, false, startedAt);
        }
        Instant cursor = startedAt;
        for (int i = 0; i < stages.size(); i++) {
            Stage s = stages.get(i);
            Instant end = cursor.plus(s.holdDuration());
            if (now.isBefore(end)) {
                return new RolloutStatus(i, s.trafficPercent(), false, end);
            }
            cursor = end;
        }
        return new RolloutStatus(stages.size() - 1, 100, true, null);
    }
}
