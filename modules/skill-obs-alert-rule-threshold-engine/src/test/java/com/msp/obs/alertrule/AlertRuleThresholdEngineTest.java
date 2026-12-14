package com.msp.obs.alertrule;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class AlertRuleThresholdEngineTest {

    @Test
    void transitionsInactivePendingFiringAndResetsOnRecovery() {
        var engine = new AlertRuleThresholdEngine();
        var rule = new AlertRuleThresholdEngine.AlertRule("high-cpu", AlertRuleThresholdEngine.Op.GTE, 80.0, Duration.ofMinutes(2));
        Instant t0 = Instant.parse("2026-12-15T00:00:00Z");

        assertEquals(AlertRuleThresholdEngine.AlertState.INACTIVE, engine.evaluate(rule, 50.0, t0));
        assertEquals(AlertRuleThresholdEngine.AlertState.PENDING, engine.evaluate(rule, 85.0, t0.plusSeconds(10)));
        assertEquals(AlertRuleThresholdEngine.AlertState.PENDING, engine.evaluate(rule, 90.0, t0.plusSeconds(100)));
        assertEquals(AlertRuleThresholdEngine.AlertState.FIRING, engine.evaluate(rule, 82.0, t0.plusSeconds(130)));
        assertEquals(AlertRuleThresholdEngine.AlertState.INACTIVE, engine.evaluate(rule, 60.0, t0.plusSeconds(140)));
    }

    @Test
    void firesImmediatelyWhenForDurationIsZero() {
        var engine = new AlertRuleThresholdEngine();
        var rule = new AlertRuleThresholdEngine.AlertRule("err", AlertRuleThresholdEngine.Op.GT, 0.0, Duration.ZERO);
        assertEquals(AlertRuleThresholdEngine.AlertState.FIRING, engine.evaluate(rule, 1.0, Instant.now()));
    }

    @Test
    void supportsLessThanOperators() {
        var rule = new AlertRuleThresholdEngine.AlertRule("low-disk", AlertRuleThresholdEngine.Op.LT, 10.0, Duration.ZERO);
        assertTrue(rule.matches(9.9));
        assertFalse(rule.matches(10.0));
    }
}
