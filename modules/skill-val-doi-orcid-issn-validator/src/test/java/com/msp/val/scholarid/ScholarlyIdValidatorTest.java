package com.msp.val.scholarid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScholarlyIdValidatorTest {

    @Test
    void validatesOrcidWithIso7064Mod11_2() {
        assertTrue(ScholarlyIdValidator.isValidOrcid("0000-0002-1825-0097"));
        assertTrue(ScholarlyIdValidator.isValidOrcid("0000-0001-5109-3700"));
        assertTrue(ScholarlyIdValidator.isValidOrcid("0000-0002-1694-233X"));
        assertFalse(ScholarlyIdValidator.isValidOrcid("0000-0002-1825-0098"));
    }

    @Test
    void validatesIssnWithMod11AndXCheckDigit() {
        assertTrue(ScholarlyIdValidator.isValidIssn("0378-5955"));
        assertTrue(ScholarlyIdValidator.isValidIssn("2434-561X"));
        assertFalse(ScholarlyIdValidator.isValidIssn("0378-5956"));
    }

    @Test
    void validatesDoiStringsAndUrlPrefixes() {
        assertTrue(ScholarlyIdValidator.isValidDoi("10.1000/182"));
        assertTrue(ScholarlyIdValidator.isValidDoi("https://doi.org/10.1038/nphys1170"));
        assertTrue(ScholarlyIdValidator.isValidDoi("doi:10.1145/3292500.3330701"));
        assertFalse(ScholarlyIdValidator.isValidDoi("11.1000/182"));
        assertFalse(ScholarlyIdValidator.isValidDoi("10.123/abc"));
    }
}
