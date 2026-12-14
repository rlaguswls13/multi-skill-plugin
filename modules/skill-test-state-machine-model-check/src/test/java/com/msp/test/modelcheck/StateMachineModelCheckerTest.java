package com.msp.test.modelcheck;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StateMachineModelCheckerTest {

    @Test
    void findsShortestCounterexampleWhenInvariantViolated() {
        var report = StateMachineModelChecker.check(
                0,
                s -> s < 5 ? List.of(s + 1, s + 2) : List.of(),
                s -> s < 4,
                100);
        assertFalse(report.invariantHeld());
        assertEquals(List.of(0, 2, 4), report.counterexampleTrace());
    }

    @Test
    void verifiesSafeSystemAndReportsDeadlockTerminalStates() {
        var report = StateMachineModelChecker.check(
                "START",
                s -> switch (s) {
                    case "START" -> List.of("RUNNING");
                    case "RUNNING" -> List.of("DONE");
                    default -> List.of();
                },
                s -> !s.equals("ERROR"),
                100);
        assertTrue(report.invariantHeld());
        assertEquals(3, report.exploredStates());
        assertEquals(List.of("DONE"), report.deadlockStates());
    }

    @Test
    void rejectsNonPositiveMaxStates() {
        assertThrows(IllegalArgumentException.class, () -> StateMachineModelChecker.check(0, s -> List.of(), s -> true, 0));
    }
}
