package com.msp.bin.huffman;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CanonicalHuffmanCodecTest {

    @Test
    void emptyInputRoundTrip() {
        byte[] compressed = CanonicalHuffmanCodec.compress(new byte[0]);
        assertArrayEquals(new byte[]{0, 0, 0, 0}, compressed);
        assertArrayEquals(new byte[0], CanonicalHuffmanCodec.decompress(compressed));
    }

    @Test
    void singleSymbolInputsRoundTripAndCompressWell() {
        byte[] oneByte = new byte[]{0x42};
        assertArrayEquals(oneByte, CanonicalHuffmanCodec.decompress(CanonicalHuffmanCodec.compress(oneByte)));

        byte[] repeated = new byte[4096];
        Arrays.fill(repeated, (byte) 'Z');
        byte[] compressed = CanonicalHuffmanCodec.compress(repeated);
        // 1 bit per symbol -> ~512 bytes + 7 bytes header
        assertTrue(compressed.length < 530, "Expected ~519 bytes, got " + compressed.length);
        assertArrayEquals(repeated, CanonicalHuffmanCodec.decompress(compressed));
    }

    @Test
    void englishTextCompressesSignificantlyAndRoundTrips() {
        String text = ("Canonical Huffman coding assigns shorter bit sequences to frequent bytes "
                + "and stores only the compact symbol-length table in the header. ").repeat(30);
        byte[] raw = text.getBytes(StandardCharsets.UTF_8);

        byte[] compressed = CanonicalHuffmanCodec.compress(raw);
        assertTrue(compressed.length < raw.length * 0.65,
                "Expected compression ratio < 65%, got " + compressed.length + "/" + raw.length);
        assertArrayEquals(raw, CanonicalHuffmanCodec.decompress(compressed));

        int[] lengths = CanonicalHuffmanCodec.computeCodeLengths(raw);
        assertTrue(lengths[' '] > 0 && lengths['C'] > 0 && lengths[' '] < lengths['C']);
    }

    @Test
    void full256SymbolAlphabetAndRandomBytesRoundTrip() {
        byte[] allBytes = new byte[256 * 10];
        for (int i = 0; i < allBytes.length; i++) {
            allBytes[i] = (byte) (i & 0xFF);
        }
        assertArrayEquals(allBytes, CanonicalHuffmanCodec.decompress(CanonicalHuffmanCodec.compress(allBytes)));

        Random rng = new Random(999L);
        byte[] random = new byte[2048];
        rng.nextBytes(random);
        assertArrayEquals(random, CanonicalHuffmanCodec.decompress(CanonicalHuffmanCodec.compress(random)));
    }

    @Test
    void skewedDistributionProducesDeepCanonicalCodesAndRoundTrips() {
        // Construct skewed frequency distribution (1, 2, 4, 8, ... up to 16 symbols)
        int total = (1 << 16) - 1;
        byte[] skewed = new byte[total];
        int pos = 0;
        for (int sym = 0; sym < 16; sym++) {
            int count = 1 << sym;
            Arrays.fill(skewed, pos, pos + count, (byte) sym);
            pos += count;
        }
        byte[] compressed = CanonicalHuffmanCodec.compress(skewed);
        assertTrue(compressed.length < skewed.length / 3);
        assertArrayEquals(skewed, CanonicalHuffmanCodec.decompress(compressed));
    }

    @Test
    void corruptedHeadersAndTruncatedStreamsThrowIllegalArgument() {
        assertThrows(NullPointerException.class, () -> CanonicalHuffmanCodec.compress(null));
        assertThrows(NullPointerException.class, () -> CanonicalHuffmanCodec.decompress(null));
        assertThrows(IllegalArgumentException.class, () -> CanonicalHuffmanCodec.decompress(new byte[]{1, 2}));
        // Negative length
        assertThrows(IllegalArgumentException.class, () -> CanonicalHuffmanCodec.decompress(new byte[]{(byte) 0xFF, 0, 0, 1}));
        // Truncated bitstream
        byte[] valid = CanonicalHuffmanCodec.compress("hello canonical huffman!".getBytes(StandardCharsets.UTF_8));
        byte[] truncated = Arrays.copyOf(valid, valid.length - 3);
        assertThrows(IllegalArgumentException.class, () -> CanonicalHuffmanCodec.decompress(truncated));
    }
}
