package com.msp.bin.lz4;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class Lz4BlockCodecTest {

    @Test
    void compressesAndDecompressesTextPayload() {
        String text = ("{\"event\":\"telemetry\",\"region\":\"ap-northeast-2\",\"status\":\"OK\","
                + "\"message\":\"multi-skill-plugin pure java lz4 block codec test payload\"}\n").repeat(25);
        byte[] original = text.getBytes(StandardCharsets.UTF_8);

        byte[] compressed = Lz4BlockCodec.compressBlock(original);
        assertTrue(compressed.length < original.length / 3,
                "Expected significant compression, got " + compressed.length + " vs " + original.length);

        byte[] restored = Lz4BlockCodec.decompressBlock(compressed, original.length);
        assertArrayEquals(original, restored);
    }

    @Test
    void handlesHighlyRepetitiveDataWithOverlappingRleMatches() {
        byte[] original = new byte[10_000];
        Arrays.fill(original, (byte) 'A');

        byte[] compressed = Lz4BlockCodec.compressBlock(original);
        assertTrue(compressed.length < 100, "10KB of 'A' should compress under 100 bytes, got " + compressed.length);

        byte[] restored = Lz4BlockCodec.decompressBlock(compressed, original.length);
        assertArrayEquals(original, restored);
    }

    @Test
    void roundTripsIncompressibleRandomBytesExceeding255Literals() {
        byte[] original = new byte[2_048];
        new Random(20261208L).nextBytes(original);

        byte[] compressed = Lz4BlockCodec.compressBlock(original);
        byte[] restored = Lz4BlockCodec.decompressBlock(compressed, original.length);
        assertArrayEquals(original, restored);
    }

    @Test
    void handlesEmptyAndTinyInputs() {
        assertArrayEquals(new byte[0], Lz4BlockCodec.compressBlock(new byte[0]));
        assertArrayEquals(new byte[0], Lz4BlockCodec.decompressBlock(new byte[0], 0));

        for (int len : new int[]{1, 4, 5, 11, 12, 13, 15, 16}) {
            byte[] src = new byte[len];
            for (int i = 0; i < len; i++) {
                src[i] = (byte) ('a' + (i % 7));
            }
            byte[] compressed = Lz4BlockCodec.compressBlock(src);
            byte[] restored = Lz4BlockCodec.decompressBlock(compressed, src.length);
            assertArrayEquals(src, restored, "Failed round-trip for length " + len);
        }
    }

    @Test
    void roundTripsLengthPrefixedFraming() {
        byte[] original = "LZ4-FRAME-DATA-0123456789-".repeat(40).getBytes(StandardCharsets.UTF_8);
        byte[] framed = Lz4BlockCodec.compressWithLengthPrefix(original);
        byte[] restored = Lz4BlockCodec.decompressWithLengthPrefix(framed);
        assertArrayEquals(original, restored);

        byte[] emptyFramed = Lz4BlockCodec.compressWithLengthPrefix(new byte[0]);
        assertEquals(4, emptyFramed.length);
        assertArrayEquals(new byte[0], Lz4BlockCodec.decompressWithLengthPrefix(emptyFramed));
    }

    @Test
    void rejectsMalformedOrCorruptBlocks() {
        // Zero offset is illegal in LZ4
        byte[] zeroOffset = new byte[]{0x40, 'a', 'b', 'c', 'd', 0x00, 0x00};
        assertThrows(IllegalArgumentException.class, () -> Lz4BlockCodec.decompressBlock(zeroOffset, 10));

        // Truncated literals
        byte[] truncated = new byte[]{0x50, 'a', 'b'};
        assertThrows(IllegalArgumentException.class, () -> Lz4BlockCodec.decompressBlock(truncated, 5));

        // Wrong expected uncompressed length
        byte[] valid = Lz4BlockCodec.compressBlock("hello world hello world".getBytes(StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class, () -> Lz4BlockCodec.decompressBlock(valid, 5));

        assertThrows(IllegalArgumentException.class, () -> Lz4BlockCodec.decompressWithLengthPrefix(new byte[]{1, 2}));
        assertThrows(NullPointerException.class, () -> Lz4BlockCodec.compressBlock(null));
    }
}
