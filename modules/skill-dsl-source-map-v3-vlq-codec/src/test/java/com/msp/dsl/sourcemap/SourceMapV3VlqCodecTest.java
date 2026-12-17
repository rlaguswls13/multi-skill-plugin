package com.msp.dsl.sourcemap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SourceMapV3VlqCodecTest {

    @Test
    void matchesStandardSourceMapV3VlqVectors() {
        assertEquals("A", SourceMapV3VlqCodec.encodeSigned(0));
        assertEquals("C", SourceMapV3VlqCodec.encodeSigned(1));
        assertEquals("D", SourceMapV3VlqCodec.encodeSigned(-1));
        assertEquals("AAAA", SourceMapV3VlqCodec.encodeSegment(0, 0, 0, 0));
        assertArrayEquals(new int[]{0, 0, 0, 0}, SourceMapV3VlqCodec.decodeSegment("AAAA"));
    }

    @Test
    void roundTripsLargePositiveAndNegativeIntegers() {
        int[] vals = {0, 15, -16, 1234, -9876, 42};
        String enc = SourceMapV3VlqCodec.encodeSegment(vals);
        assertArrayEquals(vals, SourceMapV3VlqCodec.decodeSegment(enc));
    }

    @Test
    void rejectsInvalidCharactersOrTruncatedVlq() {
        assertThrows(IllegalArgumentException.class, () -> SourceMapV3VlqCodec.decodeSegment("!!!"));
        assertThrows(IllegalArgumentException.class, () -> SourceMapV3VlqCodec.decodeSegment("g")); // continuation bit set with no next char
    }
}
