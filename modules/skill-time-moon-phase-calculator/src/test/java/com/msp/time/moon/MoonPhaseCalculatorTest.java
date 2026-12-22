package com.msp.time.moon;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class MoonPhaseCalculatorTest {

    @Test
    void identifiesNewMoonAtEpochAndFullMoonHalfCycleLater() {
        var nm = MoonPhaseCalculator.calculate(Instant.parse("2000-01-06T18:14:00Z"));
        assertEquals(MoonPhaseCalculator.Phase.NEW_MOON, nm.phase());
        assertEquals(0.0, nm.illumination(), 0.001);

        var fm = MoonPhaseCalculator.calculate(Instant.parse("2000-01-21T12:00:00Z"));
        assertEquals(MoonPhaseCalculator.Phase.FULL_MOON, fm.phase());
        assertTrue(fm.illumination() > 0.98);
    }

    @Test
    void computesIlluminationInUnitIntervalForAnyDate() {
        var info = MoonPhaseCalculator.calculate(LocalDate.of(2026, 9, 25));
        assertTrue(info.ageDays() >= 0.0 && info.ageDays() < MoonPhaseCalculator.SYNODIC_MONTH_DAYS);
        assertTrue(info.illumination() >= 0.0 && info.illumination() <= 1.0);
        assertNotNull(info.phase());
    }

    @Test
    void rejectsNullDate() {
        assertThrows(NullPointerException.class, () -> MoonPhaseCalculator.calculate((LocalDate) null));
    }
}
