package com.msp.time.krage;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class KoreanAgeCalculatorTest {

    @Test
    void computesManAgeBeforeAndAfterBirthday() {
        LocalDate birth = LocalDate.of(2000, 6, 15);
        var before = KoreanAgeCalculator.calculate(birth, LocalDate.of(2026, 6, 14));
        assertEquals(25, before.manAge());
        assertEquals(26, before.yearAge());
        assertEquals(27, before.koreanCountingAge());
        assertEquals(1L, before.daysUntilNextBirthday());

        var onDay = KoreanAgeCalculator.calculate(birth, LocalDate.of(2026, 6, 15));
        assertEquals(26, onDay.manAge());
        assertEquals(0L, onDay.daysUntilNextBirthday());
    }

    @Test
    void evaluatesKoreanCivilLawAdultThresholdAt19() {
        var minor = KoreanAgeCalculator.calculate(LocalDate.of(2007, 12, 20), LocalDate.of(2026, 12, 15));
        assertEquals(18, minor.manAge());
        assertFalse(minor.isAdultByCivilLaw());

        var adult = KoreanAgeCalculator.calculate(LocalDate.of(2007, 12, 10), LocalDate.of(2026, 12, 15));
        assertEquals(19, adult.manAge());
        assertTrue(adult.isAdultByCivilLaw());
    }

    @Test
    void handlesLeapDayBirthdayInNonLeapYear() {
        var res = KoreanAgeCalculator.calculate(LocalDate.of(2000, 2, 29), LocalDate.of(2026, 2, 27));
        assertEquals(25, res.manAge());
        assertEquals(1L, res.daysUntilNextBirthday()); // Feb 28 in non-leap year 2026
    }

    @Test
    void handlesNewbornOnBirthDate() {
        var res = KoreanAgeCalculator.calculate(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 15));
        assertEquals(0, res.manAge());
        assertEquals(0, res.yearAge());
        assertEquals(1, res.koreanCountingAge());
        assertEquals(0L, res.daysUntilNextBirthday());
    }

    @Test
    void rejectsFutureBirthDate() {
        assertThrows(IllegalArgumentException.class, () ->
                KoreanAgeCalculator.calculate(LocalDate.of(2027, 1, 1), LocalDate.of(2026, 12, 15)));
    }
}
