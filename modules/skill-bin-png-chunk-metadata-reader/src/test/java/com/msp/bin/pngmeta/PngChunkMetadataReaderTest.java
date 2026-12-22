package com.msp.bin.pngmeta;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class PngChunkMetadataReaderTest {

    private static byte[] buildSamplePng() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(PngChunkMetadataReader.PNG_SIGNATURE);
        byte[] ihdr = ByteBuffer.allocate(13).putInt(640).putInt(480).put((byte) 8).put((byte) 2)
                .put((byte) 0).put((byte) 0).put((byte) 0).array();
        PngChunkMetadataReader.writeChunk(out, "IHDR", ihdr);
        byte[] text = "Author\0Antigravity".getBytes(StandardCharsets.ISO_8859_1);
        PngChunkMetadataReader.writeChunk(out, "tEXt", text);
        PngChunkMetadataReader.writeChunk(out, "IDAT", new byte[]{1, 2, 3});
        PngChunkMetadataReader.writeChunk(out, "IEND", new byte[0]);
        return out.toByteArray();
    }

    @Test
    void readsIhdrDimensionsAndTextMetadataWithValidCrc() {
        byte[] png = buildSamplePng();
        var chunks = PngChunkMetadataReader.parseChunks(png);
        assertEquals(4, chunks.size());
        assertTrue(chunks.stream().allMatch(PngChunkMetadataReader.PngChunk::crcValid));

        var ihdr = PngChunkMetadataReader.readIhdr(png);
        assertEquals(640, ihdr.width());
        assertEquals(480, ihdr.height());
        assertEquals("Antigravity", PngChunkMetadataReader.extractTextMetadata(png).get("Author"));
    }

    @Test
    void stripsAncillaryTextChunksKeepingCriticalChunks() {
        byte[] stripped = PngChunkMetadataReader.stripAncillaryChunks(buildSamplePng());
        var chunks = PngChunkMetadataReader.parseChunks(stripped);
        assertEquals(3, chunks.size());
        assertTrue(PngChunkMetadataReader.extractTextMetadata(stripped).isEmpty());
    }

    @Test
    void rejectsNonPngBytes() {
        assertThrows(IllegalArgumentException.class,
                () -> PngChunkMetadataReader.parseChunks("NOT-A-PNG".getBytes(StandardCharsets.UTF_8)));
    }
}
