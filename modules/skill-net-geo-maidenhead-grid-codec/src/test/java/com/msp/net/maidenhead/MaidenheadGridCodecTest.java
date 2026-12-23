package com.msp.net.maidenhead;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MaidenheadGridCodecTest {

    @Test
    void encodesAndDecodesSeoul6CharLocator() {
        String loc = MaidenheadGridCodec.encode(37.5665, 126.9780, 6);
        assertEquals("PM37ln", loc);
        var center = MaidenheadGridCodec.decodeCenter(loc);
        assertEquals(37.5665, center.latitude(), 0.05);
        assertEquals(126.9780, center.longitude(), 0.05);
    }

    @Test
    void supports8CharHighPrecisionRoundTrip() {
        String loc = MaidenheadGridCodec.encode(51.5074, -0.1278, 8);
        var center = MaidenheadGridCodec.decodeCenter(loc);
        assertEquals(51.5074, center.latitude(), 0.005);
        assertEquals(-0.1278, center.longitude(), 0.01);
    }

    @Test
    void rejectsInvalidPrecisionAndMalformedLocator() {
        assertThrows(IllegalArgumentException.class, () -> MaidenheadGridCodec.encode(0, 0, 5));
        assertThrows(IllegalArgumentException.class, () -> MaidenheadGridCodec.decodeCenter("ZZ99"));
    }
}
