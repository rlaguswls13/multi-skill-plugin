package com.msp.bin.packbits;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class PackBitsCodecTest {

    @Test
    void appleTiffReferenceVectorDecodesExactly() {
        // Official Apple Technical Note TN1023 PackBits example
        byte[] encoded = new byte[]{
                (byte) 0xFE, (byte) 0xAA,
                0x02, (byte) 0x80, 0x00, 0x2A,
                (byte) 0xFD, (byte) 0xAA,
                0x03, (byte) 0x80, 0x00, 0x2A, 0x22,
                (byte) 0xF7, (byte) 0xAA
        };
        byte[] expected = new byte[]{
                (byte) 0xAA, (byte) 0xAA, (byte) 0xAA,
                (byte) 0x80, 0x00, 0x2A,
                (byte) 0xAA, (byte) 0xAA, (byte) 0xAA, (byte) 0xAA,
                (byte) 0x80, 0x00, 0x2A, 0x22,
                (byte) 0xAA, (byte) 0xAA, (byte) 0xAA, (byte) 0xAA, (byte) 0xAA,
                (byte) 0xAA, (byte) 0xAA, (byte) 0xAA, (byte) 0xAA, (byte) 0xAA
        };

        assertArrayEquals(expected, PackBitsCodec.decompress(encoded));
        // Round-trip re-encoded output also restores exact bytes
        byte[] reEncoded = PackBitsCodec.compress(expected);
        assertArrayEquals(expected, PackBitsCodec.decompress(reEncoded));
    }

    @Test
    void noOpControlByteMinus128IsIgnored() {
        byte[] withNoOps = new byte[]{
                (byte) 0x80,              // -128 no-op
                0x01, 0x41, 0x42,         // literal "AB"
                (byte) 0x80, (byte) 0x80, // two -128 no-ops
                (byte) 0xFE, 0x43,        // repeat 'C' 3 times
                (byte) 0x80               // trailing -128 no-op
        };
        assertArrayEquals(new byte[]{0x41, 0x42, 0x43, 0x43, 0x43}, PackBitsCodec.decompress(withNoOps));
    }

    @Test
    void emptyAndSingleByteInputsRoundTrip() {
        assertArrayEquals(new byte[0], PackBitsCodec.compress(new byte[0]));
        assertArrayEquals(new byte[0], PackBitsCodec.decompress(new byte[0]));

        byte[] single = new byte[]{0x7F};
        byte[] encoded = PackBitsCodec.compress(single);
        assertArrayEquals(new byte[]{0x00, 0x7F}, encoded);
        assertArrayEquals(single, PackBitsCodec.decompress(encoded));
    }

    @Test
    void longRepeatAndLongLiteralRunsExceeding128BytesRoundTrip() {
        // 400 identical bytes -> 4 repeat runs (128 + 128 + 128 + 16 = 8 bytes encoded!)
        byte[] repeat400 = new byte[400];
        Arrays.fill(repeat400, (byte) 0x55);
        byte[] encodedRepeat = PackBitsCodec.compress(repeat400);
        assertEquals(8, encodedRepeat.length);
        assertArrayEquals(repeat400, PackBitsCodec.decompress(encodedRepeat));

        // 300 distinct/non-repeating bytes -> 3 literal chunks
        byte[] literal300 = new byte[300];
        for (int i = 0; i < literal300.length; i++) {
            literal300[i] = (byte) (i & 0xFF);
        }
        byte[] encodedLit = PackBitsCodec.compress(literal300);
        assertArrayEquals(literal300, PackBitsCodec.decompress(encodedLit));
    }

    @Test
    void mixedBitmapScanlineAndRandomDataRoundTrip() {
        Random rng = new Random(12345L);
        byte[] mixed = new byte[2048];
        // Simulate TIFF scanline: long white runs + random pixel runs
        Arrays.fill(mixed, 0, 500, (byte) 0xFF);
        for (int i = 500; i < 900; i++) {
            mixed[i] = (byte) rng.nextInt(256);
        }
        Arrays.fill(mixed, 900, 1600, (byte) 0x00);
        for (int i = 1600; i < 2048; i++) {
            mixed[i] = (byte) rng.nextInt(256);
        }

        byte[] compressed = PackBitsCodec.compress(mixed);
        assertTrue(compressed.length < mixed.length / 2);
        assertArrayEquals(mixed, PackBitsCodec.decompress(compressed));
    }

    @Test
    void truncatedAndNullInputsThrowExceptions() {
        assertThrows(NullPointerException.class, () -> PackBitsCodec.compress(null));
        assertThrows(NullPointerException.class, () -> PackBitsCodec.decompress(null));
        // Literal says 5 bytes (header=4), only 2 provided
        assertThrows(IllegalArgumentException.class, () -> PackBitsCodec.decompress(new byte[]{4, 0x01, 0x02}));
        // Repeat run missing value byte
        assertThrows(IllegalArgumentException.class, () -> PackBitsCodec.decompress(new byte[]{(byte) -5}));
    }
}
