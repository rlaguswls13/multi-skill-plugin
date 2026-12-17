package com.msp.val.imagebomb;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;

import static org.junit.jupiter.api.Assertions.*;

class ImageDimensionBombGuardTest {

    private static byte[] fakePngHeader(int width, int height) {
        ByteBuffer buf = ByteBuffer.allocate(24);
        buf.put(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
        buf.putInt(13);
        buf.put(new byte[]{'I', 'H', 'D', 'R'});
        buf.putInt(width);
        buf.putInt(height);
        return buf.array();
    }

    @Test
    void allowsNormalSizedPng() {
        var res = ImageDimensionBombGuard.evaluate(fakePngHeader(1920, 1080), 4096, 4096, 10_000_000L);
        assertTrue(res.safe());
        assertEquals(1920, res.dimensions().width());
        assertEquals(1080, res.dimensions().height());
    }

    @Test
    void blocksPixelDecompressionBombWithoutDecoding() {
        var res = ImageDimensionBombGuard.evaluate(fakePngHeader(50_000, 50_000), 100_000, 100_000, 25_000_000L);
        assertFalse(res.safe());
        assertTrue(res.reason().contains("Total pixels"));
    }

    @Test
    void readsGifDimensions() {
        byte[] gif = {'G', 'I', 'F', '8', '9', 'a', 0x20, 0x03, 0x58, 0x02}; // 800x600 LE
        var dims = ImageDimensionBombGuard.readDimensions(gif).orElseThrow();
        assertEquals("GIF", dims.format());
        assertEquals(800, dims.width());
        assertEquals(600, dims.height());
    }
}
