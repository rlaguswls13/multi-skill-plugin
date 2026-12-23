package com.msp.fin.dunning;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Subscription payment-failure automated dunning retry scheduler with retry cadence & terminal action.
 */
public final class DunningRetryScheduler {

    public enum NextAction { RETRY_SCHEDULED, CANCEL_SUBSCRIPTION }

    public record DunningDecision(
            NextAction action,
            int attemptNumber,
            Optional<Instant> nextRetryAt,
            boolean sendReminderNotice
    ) {
    }

    private final List<Duration> retryDelays;

    public DunningRetryScheduler(List<Duration> retryDelays) {
        Objects.requireNonNull(retryDelays, "retryDelays must not be null");
        if (retryDelays.isEmpty()) throw new IllegalArgumentException("retryDelays must not be empty");
        this.retryDelays = List.copyOf(retryDelays);
    }

    public static DunningRetryScheduler standardSaas() {
        return new DunningRetryScheduler(List.of(
                Duration.ofDays(1), Duration.ofDays(3), Duration.ofDays(7), Duration.ofDays(14)));
    }

    public DunningDecision onPaymentFailed(int priorFailedAttempts, Instant failedAt) {
        Objects.requireNonNull(failedAt, "failedAt must not be null");
        if (priorFailedAttempts < 0) throw new IllegalArgumentException("priorFailedAttempts must be >= 0");
        if (priorFailedAttempts >= retryDelays.size()) {
            return new DunningDecision(NextAction.CANCEL_SUBSCRIPTION, priorFailedAttempts + 1, Optional.empty(), true);
        }
        Duration delay = retryDelays.get(priorFailedAttempts);
        return new DunningDecision(
                NextAction.RETRY_SCHEDULED,
                priorFailedAttempts + 1,
                Optional.of(failedAt.plus(delay)),
                priorFailedAttempts >= 1
        );
    }
}
