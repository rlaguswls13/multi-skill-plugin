package com.msp.sys.sha256sum;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChecksumManifestSha256SumTest {

    @Test
    void generatesAndVerifiesValidManifest(@TempDir Path tempDir) throws IOException {
        Files.writeString(tempDir.resolve("a.txt"), "alpha");
        Files.writeString(tempDir.resolve("b.txt"), "beta");
        String manifest = ChecksumManifestSha256Sum.generateManifest(tempDir, List.of("a.txt", "b.txt"));

        var report = ChecksumManifestSha256Sum.verify(tempDir, manifest);
        assertTrue(report.allValid());
        assertEquals(2, report.matched().size());
    }

    @Test
    void detectsModifiedAndMissingFiles(@TempDir Path tempDir) throws IOException {
        Files.writeString(tempDir.resolve("a.txt"), "alpha");
        Files.writeString(tempDir.resolve("b.txt"), "beta");
        String manifest = ChecksumManifestSha256Sum.generateManifest(tempDir, List.of("a.txt", "b.txt"));

        Files.writeString(tempDir.resolve("a.txt"), "tampered");
        Files.delete(tempDir.resolve("b.txt"));

        var report = ChecksumManifestSha256Sum.verify(tempDir, manifest);
        assertFalse(report.allValid());
        assertEquals(List.of("a.txt"), report.mismatched());
        assertEquals(List.of("b.txt"), report.missing());
    }

    @Test
    void rejectsMalformedManifestLine() {
        assertThrows(IllegalArgumentException.class, () -> ChecksumManifestSha256Sum.parseManifest("badline"));
    }
}
