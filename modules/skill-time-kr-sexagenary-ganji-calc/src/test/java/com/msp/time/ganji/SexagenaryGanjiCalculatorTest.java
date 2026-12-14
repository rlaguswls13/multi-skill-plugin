package com.msp.time.ganji;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SexagenaryGanjiCalculatorTest {

    @Test
    void computes2026ByeongoYearOfRedHorse() {
        var g = SexagenaryGanjiCalculator.ofYear(2026);
        assertEquals("병오", g.koreanName());
        assertEquals("丙午", g.hanjaName());
        assertEquals("말", g.zodiacAnimal());
        assertEquals("적(화)", g.elementColor());
    }

    @Test
    void computes1984GapjaCycleStart() {
        var g = SexagenaryGanjiCalculator.ofYear(1984);
        assertEquals("갑자", g.koreanName());
        assertEquals("甲子", g.hanjaName());
        assertEquals("쥐", g.zodiacAnimal());
        assertEquals(0, g.cycleIndex());
    }

    @Test
    void repeatsExactlyEvery60Years() {
        var g1 = SexagenaryGanjiCalculator.ofYear(1984);
        var g2 = SexagenaryGanjiCalculator.ofYear(2044);
        assertEquals(g1.koreanName(), g2.koreanName());
        assertEquals(g1.hanjaName(), g2.hanjaName());
        assertEquals(g1.cycleIndex(), g2.cycleIndex());
    }

    @Test
    void findsNextYearForGivenCycleIndex() {
        assertEquals(2044, SexagenaryGanjiCalculator.nextYearWithCycleIndex(1984, 0));
        assertEquals(2026, SexagenaryGanjiCalculator.nextYearWithCycleIndex(2020, 42));
    }

    @Test
    void rejectsOutOfRangeCycleIndex() {
        assertThrows(IllegalArgumentException.class, () -> SexagenaryGanjiCalculator.nextYearWithCycleIndex(2026, -1));
        assertThrows(IllegalArgumentException.class, () -> SexagenaryGanjiCalculator.nextYearWithCycleIndex(2026, 60));
    }
}
