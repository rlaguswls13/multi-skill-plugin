package com.msp.val.cronguard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CronPolicySafetyGuardTest {

    @Test
    void blocksEverySecondAndTooFrequentMinuteCrons() {
        var r1 = CronPolicySafetyGuard.evaluate("* * * * * *", 60, true);
        assertFalse(r1.allowed());
        assertEquals(1, r1.estimatedMinIntervalSeconds());

        var r2 = CronPolicySafetyGuard.evaluate("*/2 * * * *", 300, false);
        assertFalse(r2.allowed());
        assertEquals(120, r2.estimatedMinIntervalSeconds());
    }

    @Test
    void allowsSafeFiveMinuteAndHourlyCrons() {
        var r1 = CronPolicySafetyGuard.evaluate("*/5 * * * *", 300, false);
        assertTrue(r1.allowed());
        assertEquals(300, r1.estimatedMinIntervalSeconds());

        var r2 = CronPolicySafetyGuard.evaluate("0 * * * *", 300, false);
        assertTrue(r2.allowed());
        assertEquals(3600, r2.estimatedMinIntervalSeconds());
    }

    @Test
    void blocksSixFieldCronWhenSecondsDisabled() {
        var r = CronPolicySafetyGuard.evaluate("0 */10 * * * *", 300, false);
        assertFalse(r.allowed());
    }
}
