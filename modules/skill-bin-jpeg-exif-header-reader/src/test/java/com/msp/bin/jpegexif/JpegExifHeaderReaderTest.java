package com.msp.bin.jpegexif;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class JpegExifHeaderReaderTest {

    @Test
    void readsJpegDimensionsAndExifPresence() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(new byte[]{(byte) 0xFF, (byte) 0xD8}); // SOI
        out.writeBytes(new byte[]{(byte) 0xFF, (byte) 0xE1, 0x00, 0x08, 'E', 'x', 'i', 'f', 0, 0}); // APP1 Exif
        out.writeBytes(new byte[]{(byte) 0xFF, (byte) 0xC0, 0x00, 0x0B, 8, 0x04, 0x38, 0x07, (byte) 0x80, 3, 0, 0, 0}); // 1920x1080
        out.writeBytes(new byte[]{(byte) 0xFF, (byte) 0xD9}); // EOI

        var info = JpegExifHeaderReader.read(out.toByteArray());
        assertEquals(1920, info.width());
        assertEquals(1080, info.height());
        assertEquals(8, info.bitDepth());
        assertEquals(3, info.components());
        assertTrue(info.hasExif());
    }

    @Test
    void rejectsNonJpegData() {
        assertThrows(IllegalArgumentException.class, () -> JpegExifHeaderReader.read(new byte[]{1, 2, 3, 4}));
    }

    @Test
    void rejectsJpegWithoutSofMarker() {
        assertThrows(IllegalArgumentException.class,
                () -> JpegExifHeaderReader.read(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xD9}));
    }
}
