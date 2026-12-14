package com.msp.bin.lenframe;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LengthPrefixedFrameCodecTest {

    @Test
    void roundTrips4ByteAnd2ByteLengthPrefixedFrames() {
        var codec4 = new LengthPrefixedFrameCodec(4, 1024);
        byte[] wire = codec4.encodeAll(List.of("alpha".getBytes(StandardCharsets.UTF_8), "beta".getBytes(StandardCharsets.UTF_8)));
        var frames = codec4.decodeAll(wire);
        assertEquals(2, frames.size());
        assertEquals("alpha", new String(frames.get(0), StandardCharsets.UTF_8));
        assertEquals("beta", new String(frames.get(1), StandardCharsets.UTF_8));

        var codec2 = new LengthPrefixedFrameCodec(2, 256);
        assertEquals(1, codec2.decodeAll(codec2.encode("ok".getBytes())).size());
    }

    @Test
    void rejectsOversizedOrTruncatedFrames() {
        var codec = new LengthPrefixedFrameCodec(4, 4);
        assertThrows(IllegalArgumentException.class, () -> codec.encode("12345".getBytes()));
        assertThrows(IllegalArgumentException.class, () -> codec.decodeAll(new byte[]{0, 0, 0, 10, 1, 2}));
    }

    @Test
    void rejectsUnsupportedHeaderWidth() {
        assertThrows(IllegalArgumentException.class, () -> new LengthPrefixedFrameCodec(3, 100));
    }
}
