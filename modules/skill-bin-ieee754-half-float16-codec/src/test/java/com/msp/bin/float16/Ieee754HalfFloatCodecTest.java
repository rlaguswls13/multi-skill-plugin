package com.msp.bin.float16;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Ieee754HalfFloatCodecTest {

    @Test
    void matchesKnownHalfPrecisionBitPatterns() {
        assertEquals((short) 0x3C00, Ieee754HalfFloatCodec.floatToHalf(1.0f));
        assertEquals((short) 0xC000, Ieee754HalfFloatCodec.floatToHalf(-2.0f));
        assertEquals(1.0f, Ieee754HalfFloatCodec.halfToFloat((short) 0x3C00));
        assertEquals(0.5f, Ieee754HalfFloatCodec.halfToFloat((short) 0x3800));
    }

    @Test
    void handlesSpecialValuesInfinityAndNaN() {
        assertEquals(Float.POSITIVE_INFINITY,
                Ieee754HalfFloatCodec.halfToFloat(Ieee754HalfFloatCodec.floatToHalf(Float.POSITIVE_INFINITY)));
        assertTrue(Float.isNaN(
                Ieee754HalfFloatCodec.halfToFloat(Ieee754HalfFloatCodec.floatToHalf(Float.NaN))));
    }

    @Test
    void handlesSubnormalRoundTrip() {
        short minSub = 0x0001;
        float val = Ieee754HalfFloatCodec.halfToFloat(minSub);
        assertTrue(val > 0.0f && val < 1e-6f);
        assertEquals(minSub, Ieee754HalfFloatCodec.floatToHalf(val));
    }
}
