package com.msp.bin.checkdigit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CheckDigitVerifierTest {

    @Test
    void computesAndVerifiesLuhn() {
        assertEquals(3, CheckDigitVerifier.computeLuhnCheckDigit("7992739871"));
        assertTrue(CheckDigitVerifier.isValidLuhn("79927398713"));
        assertFalse(CheckDigitVerifier.isValidLuhn("79927398714"));
    }

    @Test
    void computesAndVerifiesVerhoeff() {
        assertEquals(3, CheckDigitVerifier.computeVerhoeffCheckDigit("236"));
        assertTrue(CheckDigitVerifier.isValidVerhoeff("2363"));
        assertFalse(CheckDigitVerifier.isValidVerhoeff("2633"));
    }

    @Test
    void computesAndVerifiesDamm() {
        assertEquals(4, CheckDigitVerifier.computeDammCheckDigit("572"));
        assertTrue(CheckDigitVerifier.isValidDamm("5724"));
        assertFalse(CheckDigitVerifier.isValidDamm("5274"));
    }
}
