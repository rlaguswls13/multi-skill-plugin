package com.msp.sys.zipslip;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class ZipSlipSafeExtractorTest {

    private static byte[] buildZip(String entryName, byte[] content) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            zos.putNextEntry(new ZipEntry(entryName));
            zos.write(content);
            zos.closeEntry();
        }
        return baos.toByteArray();
    }

    @Test
    void extractsSafeEntriesIntoTargetDirectory(@TempDir Path dir) throws Exception {
        byte[] zip = buildZip("sub/hello.txt", "safe".getBytes(StandardCharsets.UTF_8));
        var files = ZipSlipSafeExtractor.extract(new ByteArrayInputStream(zip), dir, new ZipSlipSafeExtractor.Limits(10, 1024));
        assertEquals(1, files.size());
        assertEquals("safe", Files.readString(files.get(0)));
    }

    @Test
    void blocksZipSlipTraversalAttack(@TempDir Path dir) throws Exception {
        byte[] evil = buildZip("../../evil.txt", "boom".getBytes(StandardCharsets.UTF_8));
        assertThrows(SecurityException.class, () ->
                ZipSlipSafeExtractor.extract(new ByteArrayInputStream(evil), dir, new ZipSlipSafeExtractor.Limits(10, 1024)));
    }

    @Test
    void blocksOversizedZipBomb(@TempDir Path dir) throws Exception {
        byte[] big = buildZip("a.txt", new byte[200]);
        assertThrows(SecurityException.class, () ->
                ZipSlipSafeExtractor.extract(new ByteArrayInputStream(big), dir, new ZipSlipSafeExtractor.Limits(10, 100)));
    }
}
