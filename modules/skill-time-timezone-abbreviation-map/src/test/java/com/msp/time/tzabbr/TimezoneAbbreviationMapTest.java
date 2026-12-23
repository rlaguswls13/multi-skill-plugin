package com.msp.time.tzabbr;

import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TimezoneAbbreviationMapTest {

    @Test
    void resolvesUnambiguousAbbreviations() {
        assertEquals(Optional.of(ZoneId.of("Asia/Seoul")), TimezoneAbbreviationMap.resolve("kst"));
        assertEquals(Optional.of(ZoneId.of("America/New_York")), TimezoneAbbreviationMap.resolve("EST"));
    }

    @Test
    void disambiguatesCstAndIstWithRegionHint() {
        assertEquals(Optional.of(ZoneId.of("Asia/Shanghai")), TimezoneAbbreviationMap.resolve("CST", "Asia"));
        assertEquals(Optional.of(ZoneId.of("America/Chicago")), TimezoneAbbreviationMap.resolve("CST", "America"));
        assertEquals(Optional.of(ZoneId.of("Europe/Dublin")), TimezoneAbbreviationMap.resolve("IST", "Europe"));
    }

    @Test
    void returnsEmptyForUnknownAbbreviation() {
        assertTrue(TimezoneAbbreviationMap.resolve("XYZ").isEmpty());
        assertTrue(TimezoneAbbreviationMap.candidates("").isEmpty());
    }
}
