package com.msp.bin.imgprobe;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ImageHeaderProberTest {

    @Test
    void probesGifAndBmpHeaders() {
        byte[] gif = new byte[]{'G', 'I', 'F', '8', '9', 'a', 0x40, 0x01, (byte) 0xF0, 0x00}; // 320x240
        var g = ImageHeaderProber.probe(gif);
        assertEquals(ImageHeaderProber.Format.GIF, g.format());
        assertEquals(320, g.width());
        assertEquals(240, g.height());

        byte[] bmp = new byte[26];
        bmp[0] = 'B'; bmp[1] = 'M';
        bmp[18] = 64; bmp[22] = 32;
        var b = ImageHeaderProber.probe(bmp);
        assertEquals(ImageHeaderProber.Format.BMP, b.format());
        assertEquals(64, b.width());
        assertEquals(32, b.height());
    }

    @Test
    void probesWebpVp8xAndIcoHeaders() {
        byte[] webp = new byte[30];
        System.arraycopy("RIFF".getBytes(), 0, webp, 0, 4);
        System.arraycopy("WEBP".getBytes(), 0, webp, 8, 4);
        System.arraycopy("VP8X".getBytes(), 0, webp, 12, 4);
        webp[24] = (byte) 99; // width - 1 = 99 => 100
        webp[27] = (byte) 49; // height - 1 = 49 => 50
        var w = ImageHeaderProber.probe(webp);
        assertEquals(ImageHeaderProber.Format.WEBP, w.format());
        assertEquals(100, w.width());
        assertEquals(50, w.height());

        byte[] ico = new byte[]{0, 0, 1, 0, 1, 0, 0, 0}; // 0 => 256x256
        var ic = ImageHeaderProber.probe(ico);
        assertEquals(ImageHeaderProber.Format.ICO, ic.format());
        assertEquals(256, ic.width());
    }

    @Test
    void rejectsUnknownMagicBytes() {
        assertThrows(IllegalArgumentException.class, () -> ImageHeaderProber.probe(new byte[]{1, 2, 3}));
    }
}
