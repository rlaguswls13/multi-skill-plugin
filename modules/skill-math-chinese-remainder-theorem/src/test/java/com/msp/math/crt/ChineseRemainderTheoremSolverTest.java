package com.msp.math.crt;

import org.junit.jupiter.api.Test;

import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChineseRemainderTheoremSolverTest {

    @Test
    void solvesClassicSunziCongruence() {
        var sol = ChineseRemainderTheoremSolver.solve(new long[]{2, 3, 2}, new long[]{3, 5, 7});
        assertEquals(BigInteger.valueOf(23), sol.value());
        assertEquals(BigInteger.valueOf(105), sol.modulus());
    }

    @Test
    void handlesNegativeRemainders() {
        var sol = ChineseRemainderTheoremSolver.solve(new long[]{-1, 1}, new long[]{5, 7});
        assertEquals(BigInteger.valueOf(29), sol.value());
    }

    @Test
    void rejectsNonCoprimeModuli() {
        assertThrows(IllegalArgumentException.class,
                () -> ChineseRemainderTheoremSolver.solve(new long[]{1, 2}, new long[]{4, 6}));
    }
}
