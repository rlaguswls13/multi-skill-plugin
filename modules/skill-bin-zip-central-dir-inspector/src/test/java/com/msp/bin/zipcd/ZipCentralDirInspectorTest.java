package com.msp.bin.zipcd;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZipCentralDirInspectorTest {

    @Test
    void inspectsEntriesWithoutDecompression() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            zos.putNextEntry(new ZipEntry("docs/readme.txt"));
            zos.write("hello zip world!".repeat(50).getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("data.json"));
            zos.write("{\"ok\":true}".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        var entries = ZipCentralDirInspector.inspect(baos.toByteArray());
        assertEquals(2, entries.size());
        assertEquals("docs/readme.txt", entries.get(0).name());
        assertEquals(800L, entries.get(0).uncompressedSize());
        assertTrue(entries.get(0).expansionRatio() > 5.0);
        assertEquals("data.json", entries.get(1).name());
    }

    @Test
    void rejectsNonZipBytes() {
        assertThrows(IllegalArgumentException.class, () -> ZipCentralDirInspector.inspect(new byte[30]));
    }

    @Test
    void rejectsTooShortInput() {
        assertThrows(IllegalArgumentException.class, () -> ZipCentralDirInspector.inspect(new byte[]{1, 2, 3}));
    }
}
