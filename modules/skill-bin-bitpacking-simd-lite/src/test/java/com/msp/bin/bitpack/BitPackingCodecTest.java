package com.msp.bin.bitpack;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BitPackingCodecTest {

    @Test
    void emptyAndAllZeroArraysRoundTrip() {
        assertEquals(0, BitPackingCodec.minBitWidth(new int[0]));
        byte[] emptyPacked = BitPackingCodec.pack(new int[0]);
        assertEquals(5, emptyPacked.length);
        assertArrayEquals(new int[0], BitPackingCodec.unpack(emptyPacked));

        int[] zeros = new int[100];
        assertEquals(1, BitPackingCodec.minBitWidth(zeros));
        byte[] zeroPacked = BitPackingCodec.pack(zeros);
        assertEquals(5 + 13, zeroPacked.length); // ceil(100 * 1 / 8) = 13 bytes
        assertArrayEquals(zeros, BitPackingCodec.unpack(zeroPacked));
    }

    @Test
    void autoMinBitWidthPacksCompactlyAndRoundTrips() {
        // Values in 0..15 -> 4 bits per int -> 2 ints per byte (8x reduction vs 32-bit int)
        int[] small = new int[256];
        for (int i = 0; i < small.length; i++) {
            small[i] = i % 16;
        }
        assertEquals(4, BitPackingCodec.minBitWidth(small));

        byte[] packed = BitPackingCodec.pack(small);
        assertEquals(5 + 128, packed.length);
        assertArrayEquals(small, BitPackingCodec.unpack(packed));
    }

    @Test
    void exhaustiveAllBitWidths1Through31RoundTrip() {
        Random rng = new Random(20260409L);
        for (int bw = 1; bw <= 31; bw++) {
            int maxVal = (bw == 31) ? Integer.MAX_VALUE : ((1 << bw) - 1);
            int[] values = new int[67]; // non-power-of-two length to stress tail padding
            values[0] = 0;
            values[1] = maxVal;
            for (int i = 2; i < values.length; i++) {
                values[i] = (bw == 31) ? (rng.nextInt() & Integer.MAX_VALUE) : rng.nextInt(maxVal + 1);
            }

            assertEquals(bw, BitPackingCodec.minBitWidth(values));
            byte[] framed = BitPackingCodec.pack(values);
            assertArrayEquals(values, BitPackingCodec.unpack(framed));

            byte[] raw = BitPackingCodec.packRaw(values, bw);
            assertEquals(BitPackingCodec.packedByteLength(values.length, bw), raw.length);
            assertArrayEquals(values, BitPackingCodec.unpackRaw(raw, values.length, bw));
        }
    }

    @Test
    void explicitWiderBitWidthRoundTrips() {
        int[] values = {1, 2, 3, 4, 5};
        byte[] packed = BitPackingCodec.pack(values, 10);
        assertEquals(10, packed[4] & 0xFF);
        assertEquals(5 + 7, packed.length); // ceil(50 / 8) = 7 bytes
        assertArrayEquals(values, BitPackingCodec.unpack(packed));
    }

    @Test
    void invalidInputsAndOverflowValuesThrowExceptions() {
        assertThrows(NullPointerException.class, () -> BitPackingCodec.pack(null));
        assertThrows(NullPointerException.class, () -> BitPackingCodec.unpack(null));
        // Negative integer rejected
        assertThrows(IllegalArgumentException.class, () -> BitPackingCodec.minBitWidth(new int[]{1, -1, 2}));
        assertThrows(IllegalArgumentException.class, () -> BitPackingCodec.pack(new int[]{-5}));
        // Value exceeds explicit bitWidth
        assertThrows(IllegalArgumentException.class, () -> BitPackingCodec.pack(new int[]{16}, 4));
        // Invalid bitWidth out of range
        assertThrows(IllegalArgumentException.class, () -> BitPackingCodec.packRaw(new int[]{1}, 0));
        assertThrows(IllegalArgumentException.class, () -> BitPackingCodec.packRaw(new int[]{1}, 32));
        // Truncated header or mismatched payload length
        assertThrows(IllegalArgumentException.class, () -> BitPackingCodec.unpack(new byte[]{0, 0, 1}));
        assertThrows(IllegalArgumentException.class, () -> BitPackingCodec.unpack(new byte[]{0, 0, 0, 10, 4, 0x00}));
    }
}
