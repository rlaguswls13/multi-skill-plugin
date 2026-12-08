package com.msp.http.contentrange;

import org.junit.jupiter.api.Test;

import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.*;

class ContentRangeTest {

    @Test
    void parsesAndBuildsSatisfiedBytesRangeWithKnownLength() {
        ContentRange range = ContentRange.parse("bytes 0-499/1234");

        assertTrue(range.isSatisfied());
        assertFalse(range.isUnsatisfied());
        assertFalse(range.isCompleteLengthUnknown());
        assertEquals("bytes", range.unit());
        assertEquals(0L, range.firstBytePos());
        assertEquals(499L, range.lastBytePos());
        assertEquals(1234L, range.completeLength());
        assertEquals(OptionalLong.of(500L), range.rangeLength());
        assertEquals(206, range.suggestedHttpStatus());
        assertEquals("bytes 0-499/1234", range.toHeaderValue());
    }

    @Test
    void parsesAndBuildsUnsatisfiedRangeForHttp416() {
        ContentRange range = ContentRange.parse("bytes */1234");

        assertTrue(range.isUnsatisfied());
        assertFalse(range.isSatisfied());
        assertEquals(1234L, range.completeLength());
        assertTrue(range.rangeLength().isEmpty());
        assertEquals(416, range.suggestedHttpStatus());
        assertEquals("bytes */1234", range.toHeaderValue());
        assertEquals(range, ContentRange.unsatisfiedBytes(1234));
    }

    @Test
    void parsesAndBuildsSatisfiedRangeWithUnknownCompleteLength() {
        ContentRange range = ContentRange.parse("BYTES 100-199/*");

        assertTrue(range.isSatisfied());
        assertTrue(range.isCompleteLengthUnknown());
        assertEquals("bytes", range.unit());
        assertEquals(OptionalLong.of(100L), range.rangeLength());
        assertEquals(206, range.suggestedHttpStatus());
        assertEquals("bytes 100-199/*", range.toHeaderValue());
        assertEquals(range, ContentRange.bytesUnknownLength(100, 199));
    }

    @Test
    void evaluatesByteRangeRequestWithClampingAndUnsatisfiableBounds() {
        // Clamped end to totalLength - 1
        ContentRange clamped = ContentRange.forByteRangeRequest(800, 2000, 1000);
        assertEquals("bytes 800-999/1000", clamped.toHeaderValue());
        assertEquals(OptionalLong.of(200L), clamped.rangeLength());

        // Start past EOF -> 416 unsatisfied
        ContentRange pastEof = ContentRange.forByteRangeRequest(1000, 1500, 1000);
        assertEquals("bytes */1000", pastEof.toHeaderValue());
        assertEquals(416, pastEof.suggestedHttpStatus());

        // Empty resource -> 416 bytes */0
        ContentRange empty = ContentRange.forByteRangeRequest(0, 10, 0);
        assertEquals("bytes */0", empty.toHeaderValue());
    }

    @Test
    void supports64BitFileOffsetsForLargeMediaStreaming() {
        long start = 4_294_967_296L; // 4 GiB
        long end = 4_295_098_367L;   // 4 GiB + 128 KiB - 1
        long total = 10_737_418_240L; // 10 GiB

        ContentRange range = ContentRange.bytes(start, end, total);
        ContentRange reparsed = ContentRange.parse(range.toHeaderValue());
        assertEquals(range, reparsed);
        assertEquals(OptionalLong.of(131_072L), reparsed.rangeLength());
    }

    @Test
    void rejectsInvalidSyntaxAndSemanticViolations() {
        assertFalse(ContentRange.isValid(""));
        assertFalse(ContentRange.isValid("bytes */*"));          // RFC 9110 forbids */*
        assertFalse(ContentRange.isValid("bytes 500-400/1000")); // first > last
        assertFalse(ContentRange.isValid("bytes 0-1000/1000"));  // last >= completeLength
        assertFalse(ContentRange.isValid("bytes 0-0/0"));        // completeLength == 0 for satisfied
        assertFalse(ContentRange.isValid("bytes -1-10/100"));    // negative position
        assertThrows(IllegalArgumentException.class, () -> ContentRange.parse("bytes 10-5/100"));
    }
}
