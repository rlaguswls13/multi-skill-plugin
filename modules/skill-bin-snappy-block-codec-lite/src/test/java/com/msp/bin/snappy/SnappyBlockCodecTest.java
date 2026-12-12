package com.msp.bin.snappy;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class SnappyBlockCodecTest {

    @Test
    void emptyAndTinyInputsRoundTrip() {
        byte[] emptyCompressed = SnappyBlockCodec.compress(new byte[0]);
        assertArrayEquals(new byte[]{0x00}, emptyCompressed);
        assertEquals(0, SnappyBlockCodec.uncompressedLength(emptyCompressed));
        assertArrayEquals(new byte[0], SnappyBlockCodec.decompress(emptyCompressed));

        for (int len = 1; len <= 10; len++) {
            byte[] data = new byte[len];
            for (int i = 0; i < len; i++) {
                data[i] = (byte) (i + 1);
            }
            byte[] compressed = SnappyBlockCodec.compress(data);
            assertEquals(len, SnappyBlockCodec.uncompressedLength(compressed));
            assertArrayEquals(data, SnappyBlockCodec.decompress(compressed));
        }
    }

    @Test
    void highlyRepetitiveRunCompressesDramatically() {
        byte[] input = new byte[12_000];
        Arrays.fill(input, (byte) 'S');

        byte[] compressed = SnappyBlockCodec.compress(input);
        assertTrue(compressed.length < 700, "Expected high compression, got " + compressed.length);
        assertEquals(input.length, SnappyBlockCodec.uncompressedLength(compressed));
        assertArrayEquals(input, SnappyBlockCodec.decompress(compressed));
    }

    @Test
    void structuredTextAndLongOffsetCopy4RoundTrip() {
        // Build > 70KB payload with repeated phrase at distance > 65535 to exercise 4-byte copy tags
        byte[] phrase = "SNAPPY-4BYTE-OFFSET-REFERENCE-BLOCK-2026!".getBytes(StandardCharsets.UTF_8);
        byte[] payload = new byte[70_000 + phrase.length * 2];
        Random rng = new Random(42L);
        rng.nextBytes(payload);
        System.arraycopy(phrase, 0, payload, 0, phrase.length);
        System.arraycopy(phrase, 0, payload, 68_000, phrase.length);

        byte[] compressed = SnappyBlockCodec.compress(payload);
        assertEquals(payload.length, SnappyBlockCodec.uncompressedLength(compressed));
        assertArrayEquals(payload, SnappyBlockCodec.decompress(compressed));
    }

    @Test
    void incompressibleRandomBytesRoundTrip() {
        Random rng = new Random(20260409L);
        byte[] randomData = new byte[4096];
        rng.nextBytes(randomData);

        byte[] compressed = SnappyBlockCodec.compress(randomData);
        assertArrayEquals(randomData, SnappyBlockCodec.decompress(compressed));
    }

    @Test
    void standardTextWithMultipleLiteralLengthsRoundTrip() {
        String text = ("Snappy is a fast compression/decompression library aiming for very high speeds "
                + "and reasonable compression. 0123456789 ").repeat(40);
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);

        byte[] compressed = SnappyBlockCodec.compress(bytes);
        assertTrue(compressed.length < bytes.length / 5);
        assertArrayEquals(bytes, SnappyBlockCodec.decompress(compressed));
    }

    @Test
    void corruptedAndInvalidInputsThrowIllegalArgument() {
        assertThrows(NullPointerException.class, () -> SnappyBlockCodec.compress(null));
        assertThrows(NullPointerException.class, () -> SnappyBlockCodec.decompress(null));
        assertThrows(IllegalArgumentException.class, () -> SnappyBlockCodec.decompress(new byte[0]));
        // Varint says 10 bytes, but no payload follows
        assertThrows(IllegalArgumentException.class, () -> SnappyBlockCodec.decompress(new byte[]{10}));
        // Invalid 1-byte copy with offset 0 at outPos 0
        assertThrows(IllegalArgumentException.class, () -> SnappyBlockCodec.decompress(new byte[]{4, 0x01, 0x00}));
    }
}
