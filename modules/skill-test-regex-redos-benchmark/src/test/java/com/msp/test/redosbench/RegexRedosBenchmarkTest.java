package com.msp.test.redosbench;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegexRedosBenchmarkTest {

    @Test
    void detectsCatastrophicBacktrackingDeterministicallyWithoutHanging() {
        var res = RegexRedosBenchmark.probe("(a+a+)+b", "a", 25, "!", 2_000L);
        assertTrue(res.vulnerable());
        assertTrue(res.stepBudgetExceeded());
    }

    @Test
    void passesLinearTimeSafeRegex() {
        var res = RegexRedosBenchmark.probe("^a+$", "a", 100, "!", 50_000L);
        assertFalse(res.vulnerable());
        assertFalse(res.stepBudgetExceeded());
        assertTrue(res.charReads() < 1_000L);
    }

    @Test
    void handlesMatchingInputCleanly() {
        var res = RegexRedosBenchmark.probe("^[a-z]+$", "ab", 20, "", 10_000L);
        assertFalse(res.vulnerable());
    }
}
