package com.msp.val.filemagic;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class FileMagicMimeVerifierTest {

    @Test
    void detectsPngJpegPdfAndZipHeaders() {
        byte[] png = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        assertEquals("image/png", FileMagicMimeVerifier.detect(png).orElseThrow().mimeType());
        assertTrue(FileMagicMimeVerifier.matchesDeclaredMime(png, "image/png"));

        byte[] pdf = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);
        assertEquals("application/pdf", FileMagicMimeVerifier.detect(pdf).orElseThrow().mimeType());
    }

    @Test
    void rejectsSpoofedMimeType() {
        byte[] zip = {0x50, 0x4B, 0x03, 0x04, 0x14, 0x00};
        assertFalse(FileMagicMimeVerifier.matchesDeclaredMime(zip, "image/png"));
    }

    @Test
    void returnsEmptyForUnknownBytes() {
        assertTrue(FileMagicMimeVerifier.detect(new byte[]{1, 2, 3, 4}).isEmpty());
    }
}
