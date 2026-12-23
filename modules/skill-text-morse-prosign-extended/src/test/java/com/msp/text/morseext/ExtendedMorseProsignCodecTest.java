package com.msp.text.morseext;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExtendedMorseProsignCodecTest {

    @Test
    void encodesAndDecodesTextWithProsigns() {
        String encoded = ExtendedMorseProsignCodec.encode("<SOS> HI <AR>");
        assertEquals("...---... / .... .. / .-.-.", encoded);
        assertEquals("<SOS> HI <AR>", ExtendedMorseProsignCodec.decode(encoded));
    }

    @Test
    void computesStandardDotUnitTiming() {
        // E = "." (1), T = "-" (3), gap = 3 -> 7 units
        assertEquals(7, ExtendedMorseProsignCodec.totalTimingUnits(". -"));
        assertTrue(ExtendedMorseProsignCodec.totalTimingUnits("...---...") > 20);
    }

    @Test
    void rejectsUnknownSymbols() {
        assertThrows(IllegalArgumentException.class, () -> ExtendedMorseProsignCodec.encode("A#B"));
        assertThrows(IllegalArgumentException.class, () -> ExtendedMorseProsignCodec.decode("........"));
    }
}
