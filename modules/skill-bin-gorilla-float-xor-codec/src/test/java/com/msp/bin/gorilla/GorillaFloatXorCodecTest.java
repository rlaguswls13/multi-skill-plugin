package com.msp.bin.gorilla;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class GorillaFloatXorCodecTest {

    @Test
    void emptyAndSingleSampleRoundTrip() {
        byte[] empty = GorillaFloatXorCodec.compress(new double[0]);
        assertArrayEquals(new byte[]{0, 0, 0, 0}, empty);
        assertArrayEquals(new double[0], GorillaFloatXorCodec.decompress(empty));

        double[] single = {3.141592653589793};
        byte[] compressed = GorillaFloatXorCodec.compress(single);
        assertEquals(12, compressed.length); // 4B count + 8B raw double
        assertArrayEquals(single, GorillaFloatXorCodec.decompress(compressed));
    }

    @Test
    void constantSeriesCompressesToNearOneBitPerSample() {
        double[] constant = new double[1000];
        Arrays.fill(constant, 42.5);

        byte[] compressed = GorillaFloatXorCodec.compress(constant);
        // 4B count + 8B first value + 999 bits (~125B) = ~137B vs 8000B raw
        assertTrue(compressed.length < 150, "Expected < 150 bytes, got " + compressed.length);
        assertArrayEquals(constant, GorillaFloatXorCodec.decompress(compressed));
    }

    @Test
    void smoothSensorTimeSeriesAchievesStrongCompression() {
        double[] temperatures = new double[500];
        double base = 24.0;
        for (int i = 0; i < temperatures.length; i++) {
            // Smooth 0.25-step sensor drift (many trailing zeros in IEEE-754 mantissa)
            temperatures[i] = base + ((i % 8) * 0.25) - ((i / 50) * 0.5);
        }

        byte[] compressed = GorillaFloatXorCodec.compress(temperatures);
        int rawBytes = temperatures.length * Double.BYTES;
        assertTrue(compressed.length < rawBytes / 3,
                "Expected < " + (rawBytes / 3) + " bytes, got " + compressed.length);
        assertArrayEquals(temperatures, GorillaFloatXorCodec.decompress(compressed));
    }

    @Test
    void specialIeee754ValuesPreserveExactBitPatterns() {
        double[] specials = {
                0.0,
                -0.0,
                Double.MIN_VALUE,
                -Double.MIN_VALUE,
                Double.MAX_VALUE,
                -Double.MAX_VALUE,
                Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY,
                Double.NaN,
                1e-308,
                -1e308
        };

        byte[] compressed = GorillaFloatXorCodec.compress(specials);
        double[] restored = GorillaFloatXorCodec.decompress(compressed);
        assertEquals(specials.length, restored.length);
        for (int i = 0; i < specials.length; i++) {
            assertEquals(Double.doubleToRawLongBits(specials[i]),
                    Double.doubleToRawLongBits(restored[i]),
                    "Bit mismatch at index " + i);
        }
    }

    @Test
    void noisyRandomDoubleSeriesRoundTripsLosslessly() {
        Random rng = new Random(2026L);
        double[] noisy = new double[400];
        for (int i = 0; i < noisy.length; i++) {
            noisy[i] = (rng.nextDouble() - 0.5) * 100_000.0;
        }

        byte[] compressed = GorillaFloatXorCodec.compress(noisy);
        assertArrayEquals(noisy, GorillaFloatXorCodec.decompress(compressed));
    }

    @Test
    void malformedAndNullInputsThrowExceptions() {
        assertThrows(NullPointerException.class, () -> GorillaFloatXorCodec.compress(null));
        assertThrows(NullPointerException.class, () -> GorillaFloatXorCodec.decompress(null));
        assertThrows(IllegalArgumentException.class, () -> GorillaFloatXorCodec.decompress(new byte[]{0, 0}));
        // Negative count
        assertThrows(IllegalArgumentException.class, () -> GorillaFloatXorCodec.decompress(new byte[]{(byte) 0xFF, 0, 0, 1}));
        // Truncated stream claiming 10 samples but only 1 present
        assertThrows(IllegalArgumentException.class, () -> GorillaFloatXorCodec.decompress(new byte[]{0, 0, 0, 10, 0, 0, 0, 0, 0, 0, 0, 0}));
    }
}
