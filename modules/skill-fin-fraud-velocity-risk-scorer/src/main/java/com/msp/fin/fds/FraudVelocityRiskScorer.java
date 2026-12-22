package com.msp.fin.fds;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Payment Fraud Detection System (FDS) velocity risk scorer evaluating IP, card token, and
 * device ID burst patterns within a sliding window to output a 0–100 score and action decision.
 */
public final class FraudVelocityRiskScorer {

    public enum Action { ALLOW, CHALLENGE, BLOCK }

    public record PaymentAttempt(String ip, String cardToken, String deviceId, long amountMinor, Instant timestamp) {}

    public record RiskAssessment(int score, Action action, List<String> reasons) {}

    private final Duration window;
    private final List<PaymentAttempt> recent = new ArrayList<>();

    public FraudVelocityRiskScorer(Duration window) {
        this.window = Objects.requireNonNull(window, "window cannot be null");
    }

    public synchronized RiskAssessment scoreAndRecord(PaymentAttempt attempt) {
        Objects.requireNonNull(attempt, "attempt cannot be null");
        Instant cutoff = attempt.timestamp().minus(window);
        recent.removeIf(a -> a.timestamp().isBefore(cutoff));

        long ipHits = recent.stream().filter(a -> Objects.equals(a.ip(), attempt.ip())).count();
        long cardHits = recent.stream().filter(a -> Objects.equals(a.cardToken(), attempt.cardToken())).count();
        long distinctCardsOnDevice = recent.stream()
                .filter(a -> Objects.equals(a.deviceId(), attempt.deviceId()))
                .map(PaymentAttempt::cardToken)
                .distinct()
                .count();

        int score = 0;
        List<String> reasons = new ArrayList<>();
        if (ipHits >= 5) {
            score += 35;
            reasons.add("HIGH_IP_VELOCITY");
        }
        if (cardHits >= 3) {
            score += 40;
            reasons.add("HIGH_CARD_VELOCITY");
        }
        if (distinctCardsOnDevice >= 3) {
            score += 45;
            reasons.add("CARD_TESTING_ON_DEVICE");
        }
        if (attempt.amountMinor() >= 5_000_000L) {
            score += 20;
            reasons.add("HIGH_TICKET_AMOUNT");
        }
        score = Math.min(100, score);
        Action action = score >= 70 ? Action.BLOCK : (score >= 35 ? Action.CHALLENGE : Action.ALLOW);
        recent.add(attempt);
        return new RiskAssessment(score, action, List.copyOf(reasons));
    }
}
