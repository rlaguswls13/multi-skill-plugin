package com.msp.test.shadowcmp;

import org.junit.jupiter.api.Test;

import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShadowTrafficComparatorTest {

    @Test
    void recordsMatchingShadowResponses() {
        var cmp = new ShadowTrafficComparator<Integer, Integer>(
                x -> x * 2, x -> x + x, Objects::equals, Runnable::run);
        var outcome = cmp.executeAndCompare(21).join();
        assertTrue(outcome.matched());
        assertEquals(42, outcome.primaryResult());
        assertEquals(1.0, cmp.stats().matchRate(), 1e-9);
    }

    @Test
    void detectsMismatchesWithoutAffectingPrimary() {
        var cmp = new ShadowTrafficComparator<Integer, Integer>(
                x -> x * 2, x -> x * 3, Objects::equals, Runnable::run);
        var outcome = cmp.executeAndCompare(5).join();
        assertFalse(outcome.matched());
        assertEquals(10, outcome.primaryResult());
        assertEquals(15, outcome.candidateResult());
        assertEquals(1, cmp.stats().mismatched());
    }

    @Test
    void isolatesCandidateExceptions() {
        var cmp = new ShadowTrafficComparator<String, String>(
                s -> "prod:" + s,
                s -> { throw new IllegalStateException("candidate boom"); },
                Objects::equals,
                Runnable::run);
        var outcome = cmp.executeAndCompare("req").join();
        assertEquals("prod:req", outcome.primaryResult());
        assertFalse(outcome.matched());
        assertNotNull(outcome.candidateError());
        assertEquals(1, cmp.stats().candidateErrors());
    }
}
