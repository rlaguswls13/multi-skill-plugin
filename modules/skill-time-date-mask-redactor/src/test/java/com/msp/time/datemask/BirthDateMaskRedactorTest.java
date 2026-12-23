package com.msp.time.datemask;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class BirthDateMaskRedactorTest {

    @Test
    void masksMonthDayAndDayOnly() {
        LocalDate dob = LocalDate.of(1994, 7, 15);
        assertEquals("1994-**-**", BirthDateMaskRedactor.redact(dob, BirthDateMaskRedactor.Policy.MASK_MONTH_DAY, null));
        assertEquals("1994-07-**", BirthDateMaskRedactor.redact(dob, BirthDateMaskRedactor.Policy.MASK_DAY_ONLY, null));
        assertEquals("1990s", BirthDateMaskRedactor.redact(dob, BirthDateMaskRedactor.Policy.DECADE_BAND, null));
    }

    @Test
    void generalizesToAgeBrackets() {
        LocalDate ref = LocalDate.of(2026, 12, 1);
        assertEquals("30-39", BirthDateMaskRedactor.redact(LocalDate.of(1994, 7, 15), BirthDateMaskRedactor.Policy.AGE_BRACKET, ref));
        assertEquals("UNDER_18", BirthDateMaskRedactor.redact(LocalDate.of(2015, 1, 1), BirthDateMaskRedactor.Policy.AGE_BRACKET, ref));
    }

    @Test
    void validatesIsoDateStringMasking() {
        assertEquals("1988-**-**", BirthDateMaskRedactor.maskIsoDateString("1988-09-17"));
        assertThrows(IllegalArgumentException.class, () -> BirthDateMaskRedactor.maskIsoDateString("invalid"));
    }
}
