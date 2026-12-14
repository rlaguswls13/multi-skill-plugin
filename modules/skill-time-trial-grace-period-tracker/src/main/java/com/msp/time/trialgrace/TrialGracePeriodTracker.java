package com.msp.time.trialgrace;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * SaaS subscription lifecycle tracker across ACTIVE_TRIAL -> GRACE_PERIOD -> EXPIRED (Pure Java 21).
 */
public final class TrialGracePeriodTracker {

    public enum Phase {
        NOT_STARTED, ACTIVE_TRIAL, GRACE_PERIOD, EXPIRED
    }

    public record TrialStatus(Phase phase, Instant trialEndsAt, Instant graceEndsAt,
                              Duration remainingInCurrentPhase, boolean accessAllowed) {
    }

    private final Duration trialDuration;
    private final Duration graceDuration;

    public TrialGracePeriodTracker(Duration trialDuration, Duration graceDuration) {
        Objects.requireNonNull(trialDuration, "trialDuration");
        Objects.requireNonNull(graceDuration, "graceDuration");
        if (trialDuration.isNegative() || trialDuration.isZero()) {
            throw new IllegalArgumentException("trialDuration must be positive");
        }
        if (graceDuration.isNegative()) {
            throw new IllegalArgumentException("graceDuration must be >= 0");
        }
        this.trialDuration = trialDuration;
        this.graceDuration = graceDuration;
    }

    public TrialStatus evaluate(Instant startedAt, Instant now) {
        Objects.requireNonNull(startedAt, "startedAt");
        Objects.requireNonNull(now, "now");
        Instant trialEnd = startedAt.plus(trialDuration);
        Instant graceEnd = trialEnd.plus(graceDuration);

        if (now.isBefore(startedAt)) {
            return new TrialStatus(Phase.NOT_STARTED, trialEnd, graceEnd, Duration.between(now, startedAt), false);
        }
        if (now.isBefore(trialEnd)) {
            return new TrialStatus(Phase.ACTIVE_TRIAL, trialEnd, graceEnd, Duration.between(now, trialEnd), true);
        }
        if (now.isBefore(graceEnd)) {
            return new TrialStatus(Phase.GRACE_PERIOD, trialEnd, graceEnd, Duration.between(now, graceEnd), true);
        }
        return new TrialStatus(Phase.EXPIRED, trialEnd, graceEnd, Duration.ZERO, false);
    }
}
