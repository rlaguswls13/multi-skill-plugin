package com.msp.time.solar;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.*;

class SunriseSunsetSolarCalcTest {

    @Test
    void computesReasonableSeoulSummerSolsticeSunriseAndSunset() {
        var times = SunriseSunsetSolarCalc.calculate(37.5665, 126.9780, LocalDate.of(2026, 6, 21));
        var kst = ZoneId.of("Asia/Seoul");
        int sunriseHour = times.sunriseUtc().withZoneSameInstant(kst).getHour();
        int sunsetHour = times.sunsetUtc().withZoneSameInstant(kst).getHour();
        assertTrue(sunriseHour == 5, "Expected ~05:11 KST, got hour " + sunriseHour);
        assertTrue(sunsetHour == 19, "Expected ~19:57 KST, got hour " + sunsetHour);
        assertTrue(times.dayLength().toHours() >= 14);
    }

    @Test
    void equinoxDayLengthIsCloseTo12Hours() {
        var times = SunriseSunsetSolarCalc.calculate(0.0, 0.0, LocalDate.of(2026, 3, 20));
        long minutes = times.dayLength().toMinutes();
        assertTrue(minutes >= 715 && minutes <= 735);
    }

    @Test
    void rejectsPolarOrInvalidCoordinates() {
        assertThrows(IllegalArgumentException.class,
                () -> SunriseSunsetSolarCalc.calculate(80.0, 0.0, LocalDate.of(2026, 6, 21)));
    }
}
