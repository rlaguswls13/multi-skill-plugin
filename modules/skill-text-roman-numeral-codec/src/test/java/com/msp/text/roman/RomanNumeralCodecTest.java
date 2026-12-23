package com.msp.text.roman;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RomanNumeralCodecTest {

    @Test
    void roundTripsCanonicalValues() {
        assertEquals("MMXXVI", RomanNumeralCodec.toRoman(2026));
        assertEquals("MCMXCIV", RomanNumeralCodec.toRoman(1994));
        assertEquals("MMMCMXCIX", RomanNumeralCodec.toRoman(3999));
        assertEquals(2026, RomanNumeralCodec.fromRoman("mmxxvi"));
        assertEquals(1994, RomanNumeralCodec.fromRoman("MCMXCIV"));
    }

    @Test
    void rejectsNonCanonicalRomanStrings() {
        assertThrows(IllegalArgumentException.class, () -> RomanNumeralCodec.fromRoman("IIII"));
        assertThrows(IllegalArgumentException.class, () -> RomanNumeralCodec.fromRoman("VV"));
        assertThrows(IllegalArgumentException.class, () -> RomanNumeralCodec.fromRoman("IC"));
    }

    @Test
    void rejectsOutOfRangeNumbers() {
        assertThrows(IllegalArgumentException.class, () -> RomanNumeralCodec.toRoman(0));
        assertThrows(IllegalArgumentException.class, () -> RomanNumeralCodec.toRoman(4000));
    }
}
