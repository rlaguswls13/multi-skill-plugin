package com.msp.val.krid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KoreanPassportDriverLicenseValidatorTest {

    @Test
    void validatesTraditionalAndNextGenKoreanPassports() {
        PassportValidationResult trad = KoreanPassportDriverLicenseValidator.validatePassport("m12345678");
        assertTrue(trad.valid());
        assertEquals("M12345678", trad.normalized());
        assertEquals(PassportType.ORDINARY, trad.type());
        assertFalse(trad.nextGenFormat());

        PassportValidationResult nextGen = KoreanPassportDriverLicenseValidator.validatePassport(" M123A4567 ");
        assertTrue(nextGen.valid());
        assertEquals("M123A4567", nextGen.normalized());
        assertEquals(PassportType.ORDINARY, nextGen.type());
        assertTrue(nextGen.nextGenFormat());

        assertEquals(PassportType.DIPLOMATIC, KoreanPassportDriverLicenseValidator.validatePassport("D00012345").type());
        assertEquals(PassportType.OFFICIAL, KoreanPassportDriverLicenseValidator.validatePassport("S111B2222").type());
        assertEquals(PassportType.OFFICIAL, KoreanPassportDriverLicenseValidator.validatePassport("G99988877").type());
        assertEquals(PassportType.RESIDENCE, KoreanPassportDriverLicenseValidator.validatePassport("R55544433").type());
    }

    @Test
    void rejectsMalformedPassports() {
        assertFalse(KoreanPassportDriverLicenseValidator.isValidPassport("X12345678")); // invalid prefix
        assertFalse(KoreanPassportDriverLicenseValidator.isValidPassport("M1234567"));  // too short
        assertFalse(KoreanPassportDriverLicenseValidator.isValidPassport("M12AB5678")); // two letters
        assertFalse(KoreanPassportDriverLicenseValidator.isValidPassport("M123456789")); // too long
        assertFalse(KoreanPassportDriverLicenseValidator.isValidPassport(""));
        assertFalse(KoreanPassportDriverLicenseValidator.isValidPassport(null));
    }

    @Test
    void validatesNumericAndHangulRegionDriverLicenses() {
        DriverLicenseValidationResult numeric = KoreanPassportDriverLicenseValidator.validateDriverLicense("11-23-123456-01");
        assertTrue(numeric.valid());
        assertEquals("11-23-123456-01", numeric.normalized());
        assertEquals("11", numeric.regionCode());
        assertEquals("서울", numeric.regionName());
        assertEquals(23, numeric.issueYearTwoDigit());
        assertEquals("123456", numeric.serialNumber());
        assertEquals("01", numeric.checkDigits());

        DriverLicenseValidationResult hangul = KoreanPassportDriverLicenseValidator.validateDriverLicense("서울-21-654321-09");
        assertTrue(hangul.valid());
        assertEquals("11-21-654321-09", hangul.normalized());
        assertEquals("서울", hangul.regionName());

        DriverLicenseValidationResult compact = KoreanPassportDriverLicenseValidator.validateDriverLicense("282499887712");
        assertTrue(compact.valid());
        assertEquals("28-24-998877-12", compact.normalized());
        assertEquals("경기북부", compact.regionName());
    }

    @Test
    void rejectsInvalidDriverLicenseRegionsAndFormats() {
        assertFalse(KoreanPassportDriverLicenseValidator.isValidDriverLicense("99-23-123456-01")); // unknown code 99
        assertFalse(KoreanPassportDriverLicenseValidator.isValidDriverLicense("27-23-123456-01")); // unused code 27
        assertFalse(KoreanPassportDriverLicenseValidator.isValidDriverLicense("평양-23-123456-01"));
        assertFalse(KoreanPassportDriverLicenseValidator.isValidDriverLicense("11-23-12345-01"));  // 5-digit serial
        assertFalse(KoreanPassportDriverLicenseValidator.isValidDriverLicense(null));
    }

    @Test
    void masksPassportAcrossAllConfigurableStyles() {
        assertEquals("M12******", KoreanPassportDriverLicenseValidator.maskPassport("M123A4567"));
        assertEquals("M12******", KoreanPassportDriverLicenseValidator.maskPassport("M123A4567", KoreanIdMaskingStyle.STANDARD));
        assertEquals("M********", KoreanPassportDriverLicenseValidator.maskPassport("M123A4567", KoreanIdMaskingStyle.STRICT));
        assertEquals("M1*****67", KoreanPassportDriverLicenseValidator.maskPassport("M123A4567", KoreanIdMaskingStyle.KEEP_ENDS));

        assertThrows(IllegalArgumentException.class, () -> KoreanPassportDriverLicenseValidator.maskPassport("INVALID"));
    }

    @Test
    void masksDriverLicenseAcrossAllConfigurableStyles() {
        assertEquals("11-23-******-**", KoreanPassportDriverLicenseValidator.maskDriverLicense("서울-23-123456-01"));
        assertEquals("11-23-******-**", KoreanPassportDriverLicenseValidator.maskDriverLicense("11-23-123456-01", KoreanIdMaskingStyle.STANDARD));
        assertEquals("**-**-******-**", KoreanPassportDriverLicenseValidator.maskDriverLicense("11-23-123456-01", KoreanIdMaskingStyle.STRICT));
        assertEquals("11-**-****56-**", KoreanPassportDriverLicenseValidator.maskDriverLicense("11-23-123456-01", KoreanIdMaskingStyle.KEEP_ENDS));

        assertThrows(IllegalArgumentException.class, () -> KoreanPassportDriverLicenseValidator.maskDriverLicense("99-23-123456-01"));
    }
}
