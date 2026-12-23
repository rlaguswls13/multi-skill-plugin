package com.msp.bin.mp3id3;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class Mp3Id3TagReaderTest {

    @Test
    void buildsAndReadsId3v23Frames() {
        byte[] tag = Mp3Id3TagReader.buildId3v23(Map.of(
                "TIT2", "Antigravity",
                "TPE1", "MSP Band",
                "TALB", "Batch 8",
                "TYER", "2026"
        ));
        var meta = Mp3Id3TagReader.read(tag);
        assertEquals("ID3v2.3.0", meta.version());
        assertEquals("Antigravity", meta.title());
        assertEquals("MSP Band", meta.artist());
        assertEquals("Batch 8", meta.album());
        assertEquals("2026", meta.year());
    }

    @Test
    void readsLegacyId3v1Footer() {
        byte[] mp3 = new byte[128];
        System.arraycopy("TAG".getBytes(StandardCharsets.US_ASCII), 0, mp3, 0, 3);
        System.arraycopy("Song".getBytes(StandardCharsets.US_ASCII), 0, mp3, 3, 4);
        System.arraycopy("Artist".getBytes(StandardCharsets.US_ASCII), 0, mp3, 33, 6);
        var meta = Mp3Id3TagReader.read(mp3);
        assertEquals("ID3v1", meta.version());
        assertEquals("Song", meta.title());
        assertEquals("Artist", meta.artist());
    }

    @Test
    void rejectsBytesWithoutId3Tag() {
        assertThrows(IllegalArgumentException.class, () -> Mp3Id3TagReader.read(new byte[]{1, 2, 3, 4}));
    }
}
