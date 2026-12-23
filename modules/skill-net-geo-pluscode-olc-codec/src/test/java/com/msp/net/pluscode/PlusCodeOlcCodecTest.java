package com.msp.net.pluscode;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlusCodeOlcCodecTest {

    @Test
    void encodesAndDecodesSeoulCoordinates() {
        String code = PlusCodeOlcCodec.encode(37.5665, 126.9780);
        assertEquals(11, code.length());
        assertEquals('+', code.charAt(8));
        var area = PlusCodeOlcCodec.decode(code);
        assertEquals(37.5665, area.centerLat(), 0.001);
        assertEquals(126.9780, area.centerLon(), 0.001);
    }

    @Test
    void handlesSouthernAndWesternHemispheres() {
        String code = PlusCodeOlcCodec.encode(-33.8688, -151.2093);
        var area = PlusCodeOlcCodec.decode(code);
        assertTrue(area.southLat() <= -33.8688 && area.northLat() >= -33.8688);
        assertTrue(area.westLon() <= -151.2093 && area.eastLon() >= -151.2093);
    }

    @Test
    void rejectsOutOfBoundsAndInvalidCodes() {
        assertThrows(IllegalArgumentException.class, () -> PlusCodeOlcCodec.encode(95.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> PlusCodeOlcCodec.decode("INVALID"));
    }
}
