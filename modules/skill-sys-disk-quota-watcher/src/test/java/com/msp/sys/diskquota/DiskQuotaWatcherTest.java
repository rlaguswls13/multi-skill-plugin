package com.msp.sys.diskquota;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DiskQuotaWatcherTest {

    @Test
    void reportsOkLevelWhenUnderWarningThreshold(@TempDir Path tempDir) throws Exception {
        Files.write(tempDir.resolve("a.bin"), new byte[200]);
        var watcher = new DiskQuotaWatcher(1000, 0.7, 0.9);
        var rep = watcher.inspect(tempDir);

        assertEquals(200L, rep.usedBytes());
        assertEquals(1L, rep.fileCount());
        assertEquals(800L, rep.remainingBytes());
        assertEquals(DiskQuotaWatcher.QuotaLevel.OK, rep.level());
    }

    @Test
    void reportsWarningLevelBetweenWarningAndCritical(@TempDir Path tempDir) throws Exception {
        Files.write(tempDir.resolve("a.bin"), new byte[750]);
        var watcher = new DiskQuotaWatcher(1000, 0.7, 0.9);
        var rep = watcher.inspect(tempDir);
        assertEquals(DiskQuotaWatcher.QuotaLevel.WARNING, rep.level());
    }

    @Test
    void reportsCriticalLevelWhenAtOrAboveCriticalThreshold(@TempDir Path tempDir) throws Exception {
        Files.createDirectories(tempDir.resolve("sub"));
        Files.write(tempDir.resolve("a.bin"), new byte[500]);
        Files.write(tempDir.resolve("sub/b.bin"), new byte[450]);

        var watcher = new DiskQuotaWatcher(1000, 0.7, 0.9);
        var rep = watcher.inspect(tempDir);
        assertEquals(950L, rep.usedBytes());
        assertEquals(2L, rep.fileCount());
        assertEquals(DiskQuotaWatcher.QuotaLevel.CRITICAL, rep.level());
    }

    @Test
    void handlesEmptyDirectory(@TempDir Path tempDir) throws Exception {
        var watcher = new DiskQuotaWatcher(100, 0.5, 0.8);
        var rep = watcher.inspect(tempDir);
        assertEquals(0L, rep.usedBytes());
        assertEquals(DiskQuotaWatcher.QuotaLevel.OK, rep.level());
    }

    @Test
    void validatesQuotaArguments() {
        assertThrows(IllegalArgumentException.class, () -> new DiskQuotaWatcher(0, 0.5, 0.8));
        assertThrows(IllegalArgumentException.class, () -> new DiskQuotaWatcher(100, 0.9, 0.5));
    }
}
