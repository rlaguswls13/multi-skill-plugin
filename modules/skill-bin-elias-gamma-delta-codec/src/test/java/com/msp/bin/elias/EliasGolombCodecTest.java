package com.msp.bin.elias;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EliasGolombCodecTest {

    @Test
    void eliasGammaCanonicalBitVectorsAndRoundTrip() {
        assertEquals("1", EliasGolombCodec.encodeGammaBits(1));
        assertEquals("010", EliasGolombCodec.encodeGammaBits(2));
        assertEquals("011", EliasGolombCodec.encodeGammaBits(3));
        assertEquals("00100", EliasGolombCodec.encodeGammaBits(4));
        assertEquals("0001001", EliasGolombCodec.encodeGammaBits(9));
        assertEquals("000010001", EliasGolombCodec.encodeGammaBits(17));

        int[] stream = {1, 2, 3, 4, 5, 7, 8, 9, 16, 17, 1024, 65535, Integer.MAX_VALUE};
        byte[] encoded = EliasGolombCodec.encodeGamma(stream);
        assertArrayEquals(stream, EliasGolombCodec.decodeGamma(encoded));
    }

    @Test
    void eliasDeltaCanonicalBitVectorsAndRoundTrip() {
        assertEquals("1", EliasGolombCodec.encodeDeltaBits(1));
        assertEquals("0100", EliasGolombCodec.encodeDeltaBits(2));
        assertEquals("0101", EliasGolombCodec.encodeDeltaBits(3));
        assertEquals("01100", EliasGolombCodec.encodeDeltaBits(4));
        assertEquals("00100001", EliasGolombCodec.encodeDeltaBits(9));
        assertEquals("001010001", EliasGolombCodec.encodeDeltaBits(17));

        int[] stream = {1, 2, 3, 4, 9, 17, 255, 4096, 1_000_000, Integer.MAX_VALUE};
        byte[] encoded = EliasGolombCodec.encodeDelta(stream);
        assertArrayEquals(stream, EliasGolombCodec.decodeDelta(encoded));

        // Elias Delta should beat Elias Gamma for large values
        int[] largeValues = new int[200];
        for (int i = 0; i < largeValues.length; i++) {
            largeValues[i] = 100_000 + i * 37;
        }
        assertTrue(EliasGolombCodec.encodeDelta(largeValues).length
                < EliasGolombCodec.encodeGamma(largeValues).length);
    }

    @Test
    void golombRiceRoundTripAcrossParametersAndCompression() {
        int[] residuals = new int[256];
        for (int i = 0; i < residuals.length; i++) {
            residuals[i] = i % 16; // small geometric-like values
        }
        for (int k : new int[]{0, 1, 2, 3, 4, 8, 16, 30}) {
            byte[] encoded = EliasGolombCodec.encodeRice(residuals, k);
            assertArrayEquals(residuals, EliasGolombCodec.decodeRice(encoded));
        }

        // k=3 should pack 256 small values (<16) far smaller than raw 1024 bytes
        byte[] compact = EliasGolombCodec.encodeRice(residuals, 3);
        assertTrue(compact.length < 200);
    }

    @Test
    void generalGolombTruncatedBinaryRoundTrip() {
        int[] data = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 15, 25, 100, 333};
        for (int m : new int[]{1, 2, 3, 5, 6, 7, 10, 13, 16, 100}) {
            byte[] encoded = EliasGolombCodec.encodeGolomb(data, m);
            assertArrayEquals(data, EliasGolombCodec.decodeGolomb(encoded));
        }
    }

    @Test
    void emptyArraysAndInvalidInputsHandledCleanly() {
        assertArrayEquals(new int[0], EliasGolombCodec.decodeGamma(EliasGolombCodec.encodeGamma(new int[0])));
        assertArrayEquals(new int[0], EliasGolombCodec.decodeDelta(EliasGolombCodec.encodeDelta(new int[0])));
        assertArrayEquals(new int[0], EliasGolombCodec.decodeRice(EliasGolombCodec.encodeRice(new int[0], 4)));
        assertArrayEquals(new int[0], EliasGolombCodec.decodeGolomb(EliasGolombCodec.encodeGolomb(new int[0], 5)));

        assertThrows(IllegalArgumentException.class, () -> EliasGolombCodec.encodeGamma(new int[]{0}));
        assertThrows(IllegalArgumentException.class, () -> EliasGolombCodec.encodeGamma(new int[]{-5}));
        assertThrows(IllegalArgumentException.class, () -> EliasGolombCodec.encodeDelta(new int[]{0}));
        assertThrows(IllegalArgumentException.class, () -> EliasGolombCodec.encodeRice(new int[]{-1}, 2));
        assertThrows(IllegalArgumentException.class, () -> EliasGolombCodec.encodeRice(new int[]{1}, -1));
        assertThrows(IllegalArgumentException.class, () -> EliasGolombCodec.encodeRice(new int[]{1}, 31));
        assertThrows(IllegalArgumentException.class, () -> EliasGolombCodec.encodeGolomb(new int[]{1}, 0));
        assertThrows(IllegalArgumentException.class, () -> EliasGolombCodec.decodeGamma(new byte[]{0, 0}));
        assertThrows(IllegalArgumentException.class, () -> EliasGolombCodec.decodeRice(new byte[]{0, 0, 0}));
        assertThrows(IllegalArgumentException.class, () -> EliasGolombCodec.decodeGolomb(new byte[]{0, 0, 0, 0}));
    }
}
