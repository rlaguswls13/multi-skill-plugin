package com.msp.text.patiencediff;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PatienceDiffAlgorithmTest {

    @Test
    void anchorsOnUniqueLinesAndDetectsChanges() {
        var a = List.of("header", "foo", "uniqueAnchor", "oldLine", "footer");
        var b = List.of("header", "bar", "uniqueAnchor", "newLine", "footer");
        var diff = PatienceDiffAlgorithm.diff(a, b);
        assertTrue(diff.contains(new PatienceDiffAlgorithm.DiffLine(PatienceDiffAlgorithm.Op.EQUAL, "uniqueAnchor")));
        assertTrue(diff.contains(new PatienceDiffAlgorithm.DiffLine(PatienceDiffAlgorithm.Op.DELETE, "oldLine")));
        assertTrue(diff.contains(new PatienceDiffAlgorithm.DiffLine(PatienceDiffAlgorithm.Op.INSERT, "newLine")));
    }

    @Test
    void returnsAllEqualForIdenticalInputs() {
        var diff = PatienceDiffAlgorithm.diff(List.of("a", "b"), List.of("a", "b"));
        assertTrue(diff.stream().allMatch(d -> d.op() == PatienceDiffAlgorithm.Op.EQUAL));
    }

    @Test
    void handlesEmptySide() {
        var ins = PatienceDiffAlgorithm.diff(List.of(), List.of("x", "y"));
        assertEquals(2, ins.size());
        assertTrue(ins.stream().allMatch(d -> d.op() == PatienceDiffAlgorithm.Op.INSERT));
    }
}
