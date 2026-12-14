package com.msp.val.vin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VinIso3779ValidatorTest {

    @Test
    void validatesWellKnownIso3779Vins() {
        assertTrue(VinIso3779Validator.isValid("1HGCM82633A004352"));
        assertTrue(VinIso3779Validator.isValid("11111111111111111"));
        var info = VinIso3779Validator.parse("1HGCM82633A004352");
        assertEquals("1HG", info.wmi());
        assertEquals('3', info.checkDigit());
        assertEquals('3', info.modelYearCode());
    }

    @Test
    void rejectsForbiddenLettersAndBadCheckDigit() {
        assertFalse(VinIso3779Validator.isValid("1HGCM82633I004352")); // I forbidden
        assertFalse(VinIso3779Validator.isValid("1HGCM82633O004352")); // O forbidden
        assertFalse(VinIso3779Validator.isValid("1HGCM82633Q004352")); // Q forbidden
        assertFalse(VinIso3779Validator.isValid("1HGCM82693A004352")); // wrong check digit
    }

    @Test
    void computesCheckDigitAccurately() {
        assertEquals('3', VinIso3779Validator.computeCheckDigit("1HGCM82603A004352"));
        assertThrows(IllegalArgumentException.class, () -> VinIso3779Validator.parse("SHORT"));
    }
}
