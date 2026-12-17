package com.msp.graph.csp;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConstraintBacktrackCspTest {

    @Test
    void solvesMapColoringCsp() {
        var colors = List.of("RED", "GREEN", "BLUE");
        var csp = new ConstraintBacktrackCsp<String, String>()
                .addVariable("A", colors)
                .addVariable("B", colors)
                .addVariable("C", colors)
                .addAllDifferent(List.of("A", "B", "C"));

        var sol = csp.solve().orElseThrow();
        assertNotEquals(sol.get("A"), sol.get("B"));
        assertNotEquals(sol.get("B"), sol.get("C"));
        assertNotEquals(sol.get("A"), sol.get("C"));
    }

    @Test
    void returnsEmptyForUnsatisfiableCsp() {
        var csp = new ConstraintBacktrackCsp<String, Integer>()
                .addVariable("X", List.of(1))
                .addVariable("Y", List.of(1))
                .addConstraint("X", "Y", (a, b) -> !a.equals(b));
        assertTrue(csp.solve().isEmpty());
    }

    @Test
    void rejectsUnregisteredConstraintVariable() {
        var csp = new ConstraintBacktrackCsp<String, Integer>().addVariable("X", List.of(1));
        assertThrows(IllegalArgumentException.class, () -> csp.addConstraint("X", "Y", Integer::equals));
    }
}
