package com.msp.val.gtin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GtinBarcodeValidatorTest {

    @Test
    void validatesEan13UpcAAndGtin8And14() {
        assertTrue(GtinBarcodeValidator.isValid("4006381333931")); // EAN-13
        assertTrue(GtinBarcodeValidator.isValid("036000291452"));  // UPC-A
        assertTrue(GtinBarcodeValidator.isValid("96385074"));      // GTIN-8
        assertTrue(GtinBarcodeValidator.isValid("10012345678902")); // GTIN-14
        assertEquals(GtinBarcodeValidator.Format.EAN_13, GtinBarcodeValidator.detectFormat("4006381333931"));
        assertEquals(GtinBarcodeValidator.Format.UPC_A_12, GtinBarcodeValidator.detectFormat("036000291452"));
    }

    @Test
    void rejectsInvalidCheckDigitAndUnsupportedLength() {
        assertFalse(GtinBarcodeValidator.isValid("4006381333932"));
        assertFalse(GtinBarcodeValidator.isValid("1234567"));
        assertThrows(IllegalArgumentException.class, () -> GtinBarcodeValidator.detectFormat("00000001"));
    }

    @Test
    void computesGs1CheckDigit() {
        assertEquals(1, GtinBarcodeValidator.computeCheckDigit("400638133393"));
        assertEquals(2, GtinBarcodeValidator.computeCheckDigit("03600029145"));
    }
}
