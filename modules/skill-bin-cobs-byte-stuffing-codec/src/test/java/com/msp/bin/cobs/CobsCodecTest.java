package com.msp.bin.cobs;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CobsCodecTest {

    @Test
    void matchesStandardCobsReferenceVectors() {
        // Cheshire & Baker (1999) / standard COBS test vectors
        assertArrayEquals(new byte[]{0x01, 0x01}, CobsCodec.encode(new byte[]{0x00}));
        assertArrayEquals(new byte[]{0x01, 0x01, 0x01}, CobsCodec.encode(new byte[]{0x00, 0x00}));
        assertArrayEquals(new byte[]{0x03, 0x11, 0x22, 0x02, 0x33},
                CobsCodec.encode(new byte[]{0x11, 0x22, 0x00, 0x33}));
        assertArrayEquals(new byte[]{0x05, 0x11, 0x22, 0x33, 0x44},
                CobsCodec.encode(new byte[]{0x11, 0x22, 0x33, 0x44}));
        assertArrayEquals(new byte[]{0x02, 0x11, 0x01, 0x01, 0x01},
                CobsCodec.encode(new byte[]{0x11, 0x00, 0x00, 0x00}));

        // Decode back
        assertArrayEquals(new byte[]{0x11, 0x22, 0x00, 0x33},
                CobsCodec.decode(new byte[]{0x03, 0x11, 0x22, 0x02, 0x33}));
        assertArrayEquals(new byte[]{0x11, 0x00, 0x00, 0x00},
                CobsCodec.decode(new byte[]{0x02, 0x11, 0x01, 0x01, 0x01}));
    }

    @Test
    void handles254AndOver254NonZeroByteRunsExactly() {
        // Exactly 254 non-zero bytes -> 255 encoded bytes starting with 0xFF
        byte[] run254 = new byte[254];
        for (int i = 0; i < 254; i++) {
            run254[i] = (byte) (i + 1);
        }
        byte[] enc254 = CobsCodec.encode(run254);
        assertEquals(255, enc254.length);
        assertEquals((byte) 0xFF, enc254[0]);
        assertNoZeroBytes(enc254);
        assertArrayEquals(run254, CobsCodec.decode(enc254));

        // 255 non-zero bytes -> 257 encoded bytes: [0xFF, 254 bytes, 0x02, byte255]
        byte[] run255 = Arrays.copyOf(run254, 255);
        run255[254] = (byte) 0xFF;
        byte[] enc255 = CobsCodec.encode(run255);
        assertEquals(257, enc255.length);
        assertEquals((byte) 0xFF, enc255[0]);
        assertEquals((byte) 0x02, enc255[255]);
        assertNoZeroBytes(enc255);
        assertArrayEquals(run255, CobsCodec.decode(enc255));

        // 254 non-zero bytes followed by 0x00 -> [0xFF, 254 bytes, 0x01, 0x01]
        byte[] run254Zero = Arrays.copyOf(run254, 255);
        run254Zero[254] = 0x00;
        byte[] enc254Zero = CobsCodec.encode(run254Zero);
        assertEquals(257, enc254Zero.length);
        assertNoZeroBytes(enc254Zero);
        assertArrayEquals(run254Zero, CobsCodec.decode(enc254Zero));

        // 600 non-zero bytes (> 2 full 254-byte blocks)
        byte[] run600 = new byte[600];
        Arrays.fill(run600, (byte) 0x5A);
        byte[] enc600 = CobsCodec.encode(run600);
        assertNoZeroBytes(enc600);
        assertArrayEquals(run600, CobsCodec.decode(enc600));
    }

    @Test
    void handlesEmptyPayloadAndFraming() {
        byte[] encodedEmpty = CobsCodec.encode(new byte[0]);
        assertArrayEquals(new byte[]{0x01}, encodedEmpty);
        assertArrayEquals(new byte[0], CobsCodec.decode(encodedEmpty));

        byte[] payload = new byte[]{0x00, 0x42, 0x00, (byte) 0xFF, 0x00};
        byte[] frame = CobsCodec.encodeFrame(payload);
        assertEquals(0x00, frame[frame.length - 1]);
        for (int i = 0; i < frame.length - 1; i++) {
            assertNotEquals(0x00, frame[i], "Frame must contain 0x00 only at trailing delimiter");
        }
        assertArrayEquals(payload, CobsCodec.decodeFrame(frame));
    }

    @Test
    void roundTripsRandomBinaryPayloadsWithZeroByteGuarantee() {
        Random random = new Random(9562L);
        for (int size : new int[]{1, 7, 64, 253, 254, 255, 512, 1024}) {
            byte[] payload = new byte[size];
            random.nextBytes(payload);
            byte[] encoded = CobsCodec.encode(payload);
            assertNoZeroBytes(encoded);
            assertTrue(encoded.length <= CobsCodec.maxEncodedLength(size));
            assertArrayEquals(payload, CobsCodec.decode(encoded));
        }
    }

    @Test
    void rejectsInvalidCobsInputs() {
        assertThrows(IllegalArgumentException.class, () -> CobsCodec.decode(new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> CobsCodec.decode(new byte[]{0x00}));
        assertThrows(IllegalArgumentException.class, () -> CobsCodec.decode(new byte[]{0x03, 0x11, 0x00}));
        assertThrows(IllegalArgumentException.class, () -> CobsCodec.decode(new byte[]{0x05, 0x11, 0x22}));
        assertThrows(IllegalArgumentException.class, () -> CobsCodec.decodeFrame(new byte[]{0x02, 0x11}));
        assertThrows(IllegalArgumentException.class, () -> CobsCodec.decodeFrame(new byte[]{0x00}));
    }

    private static void assertNoZeroBytes(byte[] bytes) {
        for (int i = 0; i < bytes.length; i++) {
            assertNotEquals(0x00, bytes[i], "Found forbidden 0x00 byte at index " + i);
        }
    }
}
