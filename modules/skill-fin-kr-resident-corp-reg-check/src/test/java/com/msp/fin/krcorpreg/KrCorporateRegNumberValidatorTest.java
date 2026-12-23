package com.msp.fin.krcorpreg;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KrCorporateRegNumberValidatorTest {

    @Test
    void validatesAndFormatsValidCorporateRegNumber() {
        String prefix12 = "110111000012";
        int check = KrCorporateRegNumberValidator.computeCheckDigit(prefix12);
        String valid = prefix12 + check;
        assertTrue(KrCorporateRegNumberValidator.isValid(valid));
        assertEquals("110111-000012" + check, KrCorporateRegNumberValidator.formatHyphenated(valid));
    }

    @Test
    void rejectsWrongCheckDigitOrLength() {
        String prefix12 = "110111000012";
        int wrong = (KrCorporateRegNumberValidator.computeCheckDigit(prefix12) + 1) % 10;
        assertFalse(KrCorporateRegNumberValidator.isValid(prefix12 + wrong));
        assertFalse(KrCorporateRegNumberValidator.isValid("12345"));
    }

    @Test
    void throwsOnFormattingInvalidNumber() {
        assertThrows(IllegalArgumentException.class, () -> KrCorporateRegNumberValidator.formatHyphenated("000"));
    }
}
