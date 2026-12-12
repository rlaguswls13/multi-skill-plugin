package com.msp.sys.rollingfile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RollingFileAppenderTest {

    @Test
    void appendsLinesWithoutRotationUnderThreshold(@TempDir Path tempDir) throws IOException {
        Path logFile = tempDir.resolve("logs/app.log");
        try (RollingFileAppender appender = RollingFileAppender.open(logFile, 1024, 3)) {
            appender.appendLine("line-1");
            appender.appendLine("line-2");
            assertEquals(0L, appender.rotationCount());
            assertEquals(14L, appender.currentFileSize());
        }
        assertEquals("line-1\nline-2\n", Files.readString(logFile, StandardCharsets.UTF_8));
        assertFalse(Files.exists(tempDir.resolve("logs/app.log.1")));
    }

    @Test
    void rotatesFilesInOrderAndCapsAtMaxBackups(@TempDir Path tempDir) throws IOException {
        Path logFile = tempDir.resolve("app.log");
        // Threshold 12 bytes: each "record-X\n" is 9 bytes, so every 2nd write triggers rotation
        try (RollingFileAppender appender = RollingFileAppender.open(logFile, 12, 2)) {
            appender.appendLine("record-1");
            appender.appendLine("record-2"); // rotates record-1 -> .1
            appender.appendLine("record-3"); // rotates record-2 -> .1, record-1 -> .2
            appender.appendLine("record-4"); // rotates record-3 -> .1, record-2 -> .2, record-1 evicted

            assertEquals(3L, appender.rotationCount());
        }

        assertEquals("record-4\n", Files.readString(logFile, StandardCharsets.UTF_8));
        assertEquals("record-3\n", Files.readString(tempDir.resolve("app.log.1"), StandardCharsets.UTF_8));
        assertEquals("record-2\n", Files.readString(tempDir.resolve("app.log.2"), StandardCharsets.UTF_8));
        assertFalse(Files.exists(tempDir.resolve("app.log.3")));
    }

    @Test
    void compressRotatedProducesValidGzipArchives(@TempDir Path tempDir) throws IOException {
        Path logFile = tempDir.resolve("service.log");
        RollingFileConfig config = RollingFileConfig.compressed(logFile, 15, 2);

        try (RollingFileAppender appender = RollingFileAppender.open(config)) {
            appender.appendLine("first-batch!");  // 13 bytes
            appender.appendLine("second-batch");  // triggers rotation -> service.log.1.gz
            appender.appendLine("third-batch!");  // triggers rotation -> .1.gz shifts to .2.gz
            assertEquals(2L, appender.rotationCount());
        }

        assertEquals("third-batch!\n", Files.readString(logFile, StandardCharsets.UTF_8));
        assertEquals("second-batch\n", readGzipUtf8(tempDir.resolve("service.log.1.gz")));
        assertEquals("first-batch!\n", readGzipUtf8(tempDir.resolve("service.log.2.gz")));
    }

    @Test
    void maxBackupsZeroTruncatesWithoutCreatingBackups(@TempDir Path tempDir) throws IOException {
        Path logFile = tempDir.resolve("ephemeral.log");
        try (RollingFileAppender appender = RollingFileAppender.open(logFile, 10, 0)) {
            appender.appendLine("alpha-12"); // 9 bytes
            appender.appendLine("beta-123"); // rotates & deletes previous
            assertEquals(1L, appender.rotationCount());
        }
        assertEquals("beta-123\n", Files.readString(logFile, StandardCharsets.UTF_8));
        assertFalse(Files.exists(tempDir.resolve("ephemeral.log.1")));
    }

    @Test
    void reopenExistingFileContinuesSizeTrackingAndRotates(@TempDir Path tempDir) throws IOException {
        Path logFile = tempDir.resolve("resume.log");
        try (RollingFileAppender first = RollingFileAppender.open(logFile, 16, 2)) {
            first.appendLine("1234567890"); // 11 bytes
        }

        try (RollingFileAppender reopened = RollingFileAppender.open(logFile, 16, 2)) {
            assertEquals(11L, reopened.currentFileSize());
            reopened.appendLine("abcdefg"); // 8 bytes -> 11 + 8 > 16 -> rotates!
            assertEquals(1L, reopened.rotationCount());
        }

        assertEquals("abcdefg\n", Files.readString(logFile, StandardCharsets.UTF_8));
        assertEquals("1234567890\n", Files.readString(tempDir.resolve("resume.log.1"), StandardCharsets.UTF_8));
    }

    @Test
    void closePreventsFurtherWritesAndInvalidConfigRejected(@TempDir Path tempDir) throws IOException {
        Path logFile = tempDir.resolve("closed.log");
        assertThrows(IllegalArgumentException.class, () -> RollingFileConfig.of(logFile, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> RollingFileConfig.of(logFile, 100, -1));

        RollingFileAppender appender = RollingFileAppender.open(logFile, 100, 1);
        appender.close();
        appender.close(); // idempotent

        assertThrows(IllegalStateException.class, () -> appender.appendLine("should-fail"));
    }

    private static String readGzipUtf8(Path gzFile) throws IOException {
        try (GZIPInputStream gz = new GZIPInputStream(Files.newInputStream(gzFile))) {
            return new String(gz.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
