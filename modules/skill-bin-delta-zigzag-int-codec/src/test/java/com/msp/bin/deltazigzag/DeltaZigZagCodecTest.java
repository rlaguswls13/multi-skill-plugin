package com.msp.bin.deltazigzag;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeltaZigZagCodecTest {

    @Test
    void zigZagBijectionHoldsForStandardAndBoundaryValues() {
        assertEquals(0, DeltaZigZagCodec.zigZagEncode(0));
        assertEquals(1, DeltaZigZagCodec.zigZagEncode(-1));
        assertEquals(2, DeltaZigZagCodec.zigZagEncode(1));
        assertEquals(3, DeltaZigZagCodec.zigZagEncode(-2));
        assertEquals(4, DeltaZigZagCodec.zigZagEncode(2));

        int[] intSamples = {0, 1, -1, 2, -2, 127, -128, 65535, -65536, Integer.MAX_VALUE, Integer.MIN_VALUE};
        for (int v : intSamples) {
            assertEquals(v, DeltaZigZagCodec.zigZagDecode(DeltaZigZagCodec.zigZagEncode(v)));
        }

        long[] longSamples = {0L, 1L, -1L, 1_000_000_000_000L, -1_000_000_000_000L, Long.MAX_VALUE, Long.MIN_VALUE};
        for (long v : longSamples) {
            assertEquals(v, DeltaZigZagCodec.zigZagDecode(DeltaZigZagCodec.zigZagEncode(v)));
        }
    }

    @Test
    void compressesMonotonicTimeSeriesIntsAndLongsCompactly() {
        long[] timestamps = new long[500];
        long base = 1_733_670_000_000L;
        for (int i = 0; i < timestamps.length; i++) {
            timestamps[i] = base + i * 1_000L + (i % 3);
        }

        byte[] encodedLongs = DeltaZigZagCodec.encodeLongs(timestamps);
        // Raw 500 longs = 4000 bytes; delta-zigzag-varint should be ~1000 bytes
        assertTrue(encodedLongs.length < 1_200, "Expected compact encoding, got " + encodedLongs.length + " bytes");
        assertArrayEquals(timestamps, DeltaZigZagCodec.decodeLongs(encodedLongs));

        int[] counters = new int[500];
        for (int i = 0; i < counters.length; i++) {
            counters[i] = 10_000 + i * 5;
        }
        byte[] encodedInts = DeltaZigZagCodec.encodeInts(counters);
        assertTrue(encodedInts.length < 600, "Expected ~1 byte per small delta, got " + encodedInts.length + " bytes");
        assertArrayEquals(counters, DeltaZigZagCodec.decodeInts(encodedInts));
    }

    @Test
    void handlesNegativeDeltasAndOscillatingSensorData() {
        int[] temps = {215, 214, 216, 212, 218, 210, 220, 205, 199, 200, 198, -50, -52, -48};
        byte[] encoded = DeltaZigZagCodec.encodeInts(temps);
        assertArrayEquals(temps, DeltaZigZagCodec.decodeInts(encoded));

        long[] balances = {100_000L, 99_500L, 102_000L, -500L, -1_000L, 0L, 50_000L};
        byte[] encodedLongs = DeltaZigZagCodec.encodeLongs(balances);
        assertArrayEquals(balances, DeltaZigZagCodec.decodeLongs(encodedLongs));
    }

    @Test
    void handlesExtremeMinMaxBoundaryTransitionsLosslessly() {
        int[] intExtremes = {
                Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, 0,
                Integer.MAX_VALUE, -1, Integer.MIN_VALUE, Integer.MIN_VALUE
        };
        assertArrayEquals(intExtremes, DeltaZigZagCodec.decodeInts(DeltaZigZagCodec.encodeInts(intExtremes)));

        long[] longExtremes = {
                Long.MIN_VALUE, Long.MAX_VALUE, Long.MIN_VALUE, 0L,
                Long.MAX_VALUE, -1L, Long.MIN_VALUE, Long.MAX_VALUE
        };
        assertArrayEquals(longExtremes, DeltaZigZagCodec.decodeLongs(DeltaZigZagCodec.encodeLongs(longExtremes)));
    }

    @Test
    void handlesEmptyAndSingleElementArrays() {
        assertArrayEquals(new int[0], DeltaZigZagCodec.decodeInts(DeltaZigZagCodec.encodeInts(new int[0])));
        assertArrayEquals(new long[0], DeltaZigZagCodec.decodeLongs(DeltaZigZagCodec.encodeLongs(new long[0])));

        assertArrayEquals(new int[]{-42}, DeltaZigZagCodec.decodeInts(DeltaZigZagCodec.encodeInts(new int[]{-42})));
        assertArrayEquals(new long[]{Long.MIN_VALUE},
                DeltaZigZagCodec.decodeLongs(DeltaZigZagCodec.encodeLongs(new long[]{Long.MIN_VALUE})));
    }

    @Test
    void rejectsEmptyTruncatedAndTrailingGarbageInputs() {
        assertThrows(IllegalArgumentException.class, () -> DeltaZigZagCodec.decodeInts(new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> DeltaZigZagCodec.decodeLongs(new byte[0]));

        // Claims 2 elements, only provides 1
        assertThrows(IllegalArgumentException.class, () -> DeltaZigZagCodec.decodeInts(new byte[]{0x02, 0x04}));
        // Truncated varint continuation bit set
        assertThrows(IllegalArgumentException.class, () -> DeltaZigZagCodec.decodeLongs(new byte[]{0x01, (byte) 0x80}));
        // Trailing garbage byte
        assertThrows(IllegalArgumentException.class, () -> DeltaZigZagCodec.decodeInts(new byte[]{0x01, 0x02, 0x00}));
    }
}
