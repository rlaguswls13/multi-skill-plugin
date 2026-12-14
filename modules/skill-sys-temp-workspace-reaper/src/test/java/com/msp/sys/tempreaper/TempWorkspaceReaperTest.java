package com.msp.sys.tempreaper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class TempWorkspaceReaperTest {

    @Test
    void deletesExpiredFilesAndDirectoriesWhileKeepingFreshOnes(@TempDir Path root) throws Exception {
        Instant now = Instant.parse("2026-12-15T12:00:00Z");
        var reaper = new TempWorkspaceReaper(Clock.fixed(now, ZoneOffset.UTC));

        Path oldFile = root.resolve("old.tmp");
        Files.write(oldFile, new byte[120]);
        Files.setLastModifiedTime(oldFile, FileTime.from(now.minus(Duration.ofHours(3))));

        Path oldDir = root.resolve("old-job");
        Files.createDirectories(oldDir);
        Files.write(oldDir.resolve("artifact.bin"), new byte[80]);
        Files.setLastModifiedTime(oldDir, FileTime.from(now.minus(Duration.ofHours(2))));

        Path freshFile = root.resolve("fresh.tmp");
        Files.write(freshFile, new byte[50]);
        Files.setLastModifiedTime(freshFile, FileTime.from(now.minus(Duration.ofMinutes(10))));

        var rep = reaper.reap(root, Duration.ofHours(1), false);
        assertEquals(2, rep.matchedEntries().size());
        assertEquals(2, rep.deletedFiles());
        assertEquals(200L, rep.reclaimedBytes());
        assertFalse(Files.exists(oldFile));
        assertFalse(Files.exists(oldDir));
        assertTrue(Files.exists(freshFile));
    }

    @Test
    void dryRunReportsWithoutDeleting(@TempDir Path root) throws Exception {
        Instant now = Instant.parse("2026-12-15T12:00:00Z");
        var reaper = new TempWorkspaceReaper(Clock.fixed(now, ZoneOffset.UTC));

        Path oldFile = root.resolve("stale.tmp");
        Files.write(oldFile, new byte[64]);
        Files.setLastModifiedTime(oldFile, FileTime.from(now.minus(Duration.ofHours(5))));

        var rep = reaper.reap(root, Duration.ofHours(1), true);
        assertTrue(rep.dryRun());
        assertEquals(1, rep.matchedEntries().size());
        assertEquals(64L, rep.reclaimedBytes());
        assertTrue(Files.exists(oldFile));
    }

    @Test
    void handlesEmptyWorkspaceCleanly(@TempDir Path root) throws Exception {
        var reaper = new TempWorkspaceReaper();
        var rep = reaper.reap(root, Duration.ofHours(1), false);
        assertTrue(rep.matchedEntries().isEmpty());
        assertEquals(0, rep.deletedFiles());
    }

    @Test
    void doesNotDeleteRootDirectoryItself(@TempDir Path root) throws Exception {
        var reaper = new TempWorkspaceReaper();
        reaper.reap(root, Duration.ZERO, false);
        assertTrue(Files.isDirectory(root));
    }

    @Test
    void rejectsNonDirectoryPath(@TempDir Path root) throws Exception {
        Path f = root.resolve("file.txt");
        Files.writeString(f, "hi");
        var reaper = new TempWorkspaceReaper();
        assertThrows(IllegalArgumentException.class, () -> reaper.reap(f, Duration.ofMinutes(1), false));
    }
}
