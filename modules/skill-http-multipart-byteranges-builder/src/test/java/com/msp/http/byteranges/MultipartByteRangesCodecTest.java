package com.msp.http.byteranges;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MultipartByteRangesCodecTest {

    @Test
    void encodesAndDecodesMultipleByteRanges() {
        var p1 = new MultipartByteRangesCodec.ByteRangePart(0, 3, 100, "text/plain", "ABCD".getBytes(StandardCharsets.UTF_8));
        var p2 = new MultipartByteRangesCodec.ByteRangePart(10, 12, 100, "text/plain", "XYZ".getBytes(StandardCharsets.UTF_8));
        byte[] encoded = MultipartByteRangesCodec.encode("BOUNDARY_123", List.of(p1, p2));

        List<MultipartByteRangesCodec.ByteRangePart> decoded = MultipartByteRangesCodec.decode("BOUNDARY_123", encoded);
        assertEquals(2, decoded.size());
        assertEquals(0, decoded.get(0).start());
        assertEquals(3, decoded.get(0).end());
        assertArrayEquals("ABCD".getBytes(StandardCharsets.UTF_8), decoded.get(0).data());
        assertEquals(10, decoded.get(1).start());
        assertArrayEquals("XYZ".getBytes(StandardCharsets.UTF_8), decoded.get(1).data());
    }

    @Test
    void formatsContentTypeHeader() {
        assertEquals("multipart/byteranges; boundary=b1", MultipartByteRangesCodec.contentTypeHeader("b1"));
    }

    @Test
    void rejectsEmptyPartsOrBlankBoundary() {
        assertThrows(IllegalArgumentException.class, () -> MultipartByteRangesCodec.encode("", List.of()));
        assertThrows(IllegalArgumentException.class, () -> MultipartByteRangesCodec.encode("b1", List.of()));
    }
}
