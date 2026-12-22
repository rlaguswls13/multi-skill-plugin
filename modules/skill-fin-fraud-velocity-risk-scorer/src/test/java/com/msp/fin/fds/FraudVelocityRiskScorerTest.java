package com.msp.fin.fds;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class FraudVelocityRiskScorerTest {

    @Test
    void allowsNormalFirstPayment() {
        var fds = new FraudVelocityRiskScorer(Duration.ofMinutes(10));
        var res = fds.scoreAndRecord(new FraudVelocityRiskScorer.PaymentAttempt("1.1.1.1", "c1", "dev1", 50_000, Instant.now()));
        assertEquals(FraudVelocityRiskScorer.Action.ALLOW, res.action());
        assertEquals(0, res.score());
    }

    @Test
    void blocksCardTestingAndHighVelocityBurst() {
        var fds = new FraudVelocityRiskScorer(Duration.ofMinutes(10));
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        for (int i = 0; i < 5; i++) {
            fds.scoreAndRecord(new FraudVelocityRiskScorer.PaymentAttempt("9.9.9.9", "card-" + i, "dev-x", 10_000, t0.plusSeconds(i)));
        }
        var res = fds.scoreAndRecord(new FraudVelocityRiskScorer.PaymentAttempt("9.9.9.9", "card-99", "dev-x", 10_000, t0.plusSeconds(10)));
        assertEquals(FraudVelocityRiskScorer.Action.BLOCK, res.action());
        assertTrue(res.reasons().contains("HIGH_IP_VELOCITY"));
        assertTrue(res.reasons().contains("CARD_TESTING_ON_DEVICE"));
    }

    @Test
    void evictsExpiredAttemptsOutsideWindow() {
        var fds = new FraudVelocityRiskScorer(Duration.ofMinutes(5));
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        for (int i = 0; i < 4; i++) {
            fds.scoreAndRecord(new FraudVelocityRiskScorer.PaymentAttempt("1.1.1.1", "c1", "d1", 1000, t0));
        }
        var later = fds.scoreAndRecord(new FraudVelocityRiskScorer.PaymentAttempt("1.1.1.1", "c1", "d1", 1000, t0.plus(Duration.ofMinutes(10))));
        assertEquals(FraudVelocityRiskScorer.Action.ALLOW, later.action());
    }
}
