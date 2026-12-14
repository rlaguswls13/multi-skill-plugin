package com.msp.val.imei;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ImeiDeviceValidatorTest {

    @Test
    void validates15DigitImeiWithLuhnAndExtractsTacSnr() {
        assertTrue(ImeiDeviceValidator.isValidImei("490154203237518"));
        assertTrue(ImeiDeviceValidator.isValidImei("49-015420-323751-8"));
        assertFalse(ImeiDeviceValidator.isValidImei("490154203237519"));
        var info = ImeiDeviceValidator.parse("490154203237518");
        assertEquals("49015420", info.tac());
        assertEquals("323751", info.serialNumber());
        assertFalse(info.imeisv());
    }

    @Test
    void validatesAndParses16DigitImeisv() {
        assertTrue(ImeiDeviceValidator.isValidImeisv("4901542032375101"));
        var info = ImeiDeviceValidator.parse("4901542032375101");
        assertTrue(info.imeisv());
        assertEquals("01", info.checkOrSv());
    }

    @Test
    void computesLuhnCheckDigitAndRejectsBadInput() {
        assertEquals(8, ImeiDeviceValidator.computeLuhnCheckDigit("49015420323751"));
        assertThrows(IllegalArgumentException.class, () -> ImeiDeviceValidator.parse("12345"));
    }
}
