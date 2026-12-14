package com.msp.test.mutation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MutationOperatorLiteTest {

    @Test
    void generatesRelationalAndArithmeticMutants() {
        var mutants = MutationOperatorLite.generateMutants("a >= b && c + 1 == d");
        assertTrue(mutants.size() >= 4);
        assertTrue(mutants.stream().anyMatch(m -> m.mutatedSnippet().contains("a > b")));
        assertTrue(mutants.stream().anyMatch(m -> m.mutatedSnippet().contains("c - 1")));
    }

    @Test
    void computesMutationScoreCorrectly() {
        // false means test suite failed on mutant -> mutant killed!
        var report = MutationOperatorLite.evaluateSuite(List.of(() -> false, () -> false, () -> true, () -> false));
        assertEquals(4, report.totalMutants());
        assertEquals(3, report.killed());
        assertEquals(1, report.survived());
        assertEquals(0.75, report.mutationScore(), 1e-9);
    }

    @Test
    void returnsPerfectScoreForEmptyMutantList() {
        assertEquals(1.0, MutationOperatorLite.evaluateSuite(List.of()).mutationScore(), 1e-9);
    }
}
