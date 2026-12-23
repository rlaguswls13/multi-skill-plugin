package com.msp.math.combo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ModularCombinatoricsTest {

    private static final long MOD = 1_000_000_007L;

    @Test
    void computesExactBinomialAndPermutations() {
        var mc = new ModularCombinatorics(100, MOD);
        assertEquals(252L, mc.nCr(10, 5));
        assertEquals(120L, mc.nPr(5, 5));
        assertEquals(20L, mc.nPr(5, 2));
        assertEquals(0L, mc.nCr(5, 6));
    }

    @Test
    void computesLargeCombinationModuloPrime() {
        var mc = new ModularCombinatorics(1000, MOD);
        assertEquals(mc.nCr(100, 35), mc.nCr(100, 65));
        assertEquals(1L, mc.nCr(1000, 0));
        assertEquals(120L, mc.factorial(5));
    }

    @Test
    void rejectsInvalidBounds() {
        assertThrows(IllegalArgumentException.class, () -> new ModularCombinatorics(-1, MOD));
        assertThrows(IllegalArgumentException.class, () -> new ModularCombinatorics(5, MOD).factorial(6));
    }
}
