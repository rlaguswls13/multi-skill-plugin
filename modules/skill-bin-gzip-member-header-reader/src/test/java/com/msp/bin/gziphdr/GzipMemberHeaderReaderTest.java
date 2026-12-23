package com.msp.bin.gziphdr;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GzipMemberHeaderReaderTest {

    @Test
    void readsStandardGzipHeaderAndIsizeTrailer() throws Exception {
        byte[] payload = "Hello RFC 1952 GZIP!".getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gos = new GZIPOutputStream(baos)) {
            gos.write(payload);
        }
        var meta = GzipMemberHeaderReader.read(baos.toByteArray());
        assertEquals(8, meta.compressionMethod()); // DEFLATE
        assertEquals(payload.length, meta.isize());
    }

    @Test
    void readsOptionalFilenameFlag() {
        byte[] synthetic = new byte[]{
                0x1F, (byte) 0x8B, 8, 0x08, // magic, deflate, FNAME
                0x01, 0x00, 0x00, 0x00,     // mtime = 1
                0, 3,                       // xfl, os=Unix
                'a', '.', 't', 'x', 't', 0, // FNAME
                0, 0, 0, 0, 0, 0, 0, 0      // trailer CRC + ISIZE
        };
        var meta = GzipMemberHeaderReader.read(synthetic);
        assertEquals("a.txt", meta.originalFilename());
        assertEquals(1L, meta.mtimeEpochSeconds());
        assertEquals(3, meta.osCode());
    }

    @Test
    void rejectsInvalidMagicOrTruncatedBytes() {
        assertThrows(IllegalArgumentException.class, () -> GzipMemberHeaderReader.read(new byte[20]));
        assertThrows(IllegalArgumentException.class, () -> GzipMemberHeaderReader.read(new byte[]{0x1F, (byte) 0x8B}));
    }
}
