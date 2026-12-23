package com.msp.text.braille;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrailleUnicodeCodecTest {

    @Test
    void roundTripsLettersAndDigits() {
        String encoded = BrailleUnicodeCodec.encode("hello 2026");
        assertTrue(encoded.contains("\u283C"));
        assertEquals("hello 2026", BrailleUnicodeCodec.decode(encoded));
    }

    @Test
    void handlesFullAlphabet() {
        String az = "abcdefghijklmnopqrstuvwxyz";
        assertEquals(az, BrailleUnicodeCodec.decode(BrailleUnicodeCodec.encode(az)));
    }

    @Test
    void rejectsUnsupportedCharacters() {
        assertThrows(IllegalArgumentException.class, () -> BrailleUnicodeCodec.encode("hi@"));
        assertThrows(IllegalArgumentException.class, () -> BrailleUnicodeCodec.decode("X"));
    }
}
