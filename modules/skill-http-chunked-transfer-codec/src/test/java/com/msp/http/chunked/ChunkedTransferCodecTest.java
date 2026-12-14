package com.msp.http.chunked;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ChunkedTransferCodecTest {

    @Test
    void roundTripsChunkedPayloadWithTrailers() {
        byte[] raw = "Hello Chunked World!".getBytes(StandardCharsets.UTF_8);
        byte[] encoded = ChunkedTransferCodec.encode(raw, 6, Map.of("X-Checksum", "abc123"));
        ChunkedTransferCodec.DecodedBody decoded = ChunkedTransferCodec.decode(encoded);
        assertArrayEquals(raw, decoded.payload());
        assertEquals("abc123", decoded.trailers().get("X-Checksum"));
    }

    @Test
    void decodesChunkExtensions() {
        byte[] wire = "5;ext=1\r\nHello\r\n0\r\n\r\n".getBytes(StandardCharsets.US_ASCII);
        ChunkedTransferCodec.DecodedBody decoded = ChunkedTransferCodec.decode(wire);
        assertEquals("Hello", new String(decoded.payload(), StandardCharsets.UTF_8));
    }

    @Test
    void rejectsInvalidChunkSizeAndTruncatedStream() {
        assertThrows(IllegalArgumentException.class, () -> ChunkedTransferCodec.decode("ZZ\r\n".getBytes(StandardCharsets.US_ASCII)));
        assertThrows(IllegalArgumentException.class, () -> ChunkedTransferCodec.decode("10\r\nabc".getBytes(StandardCharsets.US_ASCII)));
    }
}
