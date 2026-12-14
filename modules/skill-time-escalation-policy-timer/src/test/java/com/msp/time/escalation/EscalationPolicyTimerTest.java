package com.msp.time.escalation;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EscalationPolicyTimerTest {

    private static EscalationPolicyTimer samplePolicy() {
        return new EscalationPolicyTimer(List.of(
                new EscalationPolicyTimer.EscalationTier(1, "oncall-primary", Duration.ofMinutes(5)),
                new EscalationPolicyTimer.EscalationTier(2, "oncall-secondary", Duration.ofMinutes(10)),
                new EscalationPolicyTimer.EscalationTier(3, "vp-engineering", Duration.ofMinutes(30))
        ));
    }

    @Test
    void staysAtLevel1BeforeFirstEscalationBoundary() {
        Instant t0 = Instant.parse("2026-12-15T00:00:00Z");
        var st = samplePolicy().evaluate(t0, null, t0.plusSeconds(120));
        assertEquals(1, st.currentLevel());
        assertEquals("oncall-primary", st.currentTarget());
        assertEquals(t0.plusSeconds(300), st.nextEscalationAt());
        assertFalse(st.maxLevelReached());
    }

    @Test
    void escalatesToLevel2AndThenLevel3() {
        Instant t0 = Instant.parse("2026-12-15T00:00:00Z");
        var st2 = samplePolicy().evaluate(t0, null, t0.plusSeconds(360)); // 6m
        assertEquals(2, st2.currentLevel());
        assertEquals("oncall-secondary", st2.currentTarget());
        assertEquals(t0.plusSeconds(900), st2.nextEscalationAt()); // 5m + 10m

        var st3 = samplePolicy().evaluate(t0, null, t0.plusSeconds(1000)); // >15m
        assertEquals(3, st3.currentLevel());
        assertEquals("vp-engineering", st3.currentTarget());
        assertTrue(st3.maxLevelReached());
        assertNull(st3.nextEscalationAt());
    }

    @Test
    void freezesEscalationAtAcknowledgedTier() {
        Instant t0 = Instant.parse("2026-12-15T00:00:00Z");
        var st = samplePolicy().evaluate(t0, t0.plusSeconds(180), t0.plusSeconds(3600));
        assertEquals(1, st.currentLevel());
        assertTrue(st.acknowledged());
        assertNull(st.nextEscalationAt());
    }

    @Test
    void supportsSingleTierPolicy() {
        var timer = new EscalationPolicyTimer(List.of(
                new EscalationPolicyTimer.EscalationTier(1, "sre", Duration.ofMinutes(5))));
        Instant t0 = Instant.parse("2026-12-15T00:00:00Z");
        var st = timer.evaluate(t0, null, t0);
        assertEquals(1, st.currentLevel());
        assertTrue(st.maxLevelReached());
    }

    @Test
    void rejectsEmptyTiersOrInvalidValues() {
        assertThrows(IllegalArgumentException.class, () -> new EscalationPolicyTimer(List.of()));
        assertThrows(IllegalArgumentException.class, () ->
                new EscalationPolicyTimer.EscalationTier(0, "a", Duration.ofSeconds(1)));
    }
}
