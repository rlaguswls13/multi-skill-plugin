package com.msp.math.bigtrans;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.MathContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BigDecimalTranscendentalTest {

    private static final MathContext MC30 = new MathContext(30);

    @Test
    void computesHighPrecisionExpAndLn() {
        BigDecimal e = BigDecimalTranscendental.exp(BigDecimal.ONE, MC30);
        assertTrue(e.toPlainString().startsWith("2.71828182845904523536028747"));

        BigDecimal lnE = BigDecimalTranscendental.ln(e, new MathContext(25));
        assertEquals(0, lnE.subtract(BigDecimal.ONE).abs().compareTo(new BigDecimal("1E-20")) <= 0 ? 0 : 1);
    }

    @Test
    void computesFractionalPowerAndSqrt() {
        BigDecimal cubeRoot8 = BigDecimalTranscendental.pow(
                BigDecimal.valueOf(8), new BigDecimal("1").divide(BigDecimal.valueOf(3), MC30), new MathContext(20));
        assertTrue(cubeRoot8.subtract(BigDecimal.valueOf(2)).abs().compareTo(new BigDecimal("1E-15")) < 0);

        BigDecimal sqrt2 = BigDecimalTranscendental.sqrt(BigDecimal.valueOf(2), MC30);
        assertTrue(sqrt2.toPlainString().startsWith("1.41421356237309504880168872"));
    }

    @Test
    void rejectsNonPositiveDomainValues() {
        assertThrows(IllegalArgumentException.class, () -> BigDecimalTranscendental.ln(BigDecimal.ZERO, MC30));
        assertThrows(IllegalArgumentException.class, () -> BigDecimalTranscendental.sqrt(BigDecimal.valueOf(-1), MC30));
        assertThrows(IllegalArgumentException.class, () -> BigDecimalTranscendental.pow(BigDecimal.ZERO, BigDecimal.ONE, MC30));
    }
}
