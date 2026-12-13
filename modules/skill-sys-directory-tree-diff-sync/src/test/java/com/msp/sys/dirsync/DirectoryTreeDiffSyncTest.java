package com.msp.sys.dirsync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DirectoryTreeDiffSyncTest {

    @Test
    void plansAddUpdateDeleteAndUnchangedByContentHash(@TempDir Path tempDir) throws IOException {
        Path src = tempDir.resolve("src");
        Path tgt = tempDir.resolve("tgt");

        write(src.resolve("same.txt"), "unchanged-content");
        write(tgt.resolve("same.txt"), "unchanged-content");

        write(src.resolve("sub/changed-hash.txt"), "AAAA");
        write(tgt.resolve("sub/changed-hash.txt"), "BBBB"); // same size, different hash

        write(src.resolve("sub/added.txt"), "brand-new");
        write(tgt.resolve("orphan/old.txt"), "remove-me");

        SyncPlan plan = DirectoryTreeDiffSync.plan(src, tgt);

        assertTrue(plan.hasChanges());
        assertEquals(List.of("sub/added.txt"), plan.added().stream().map(SyncAction::relativePath).toList());
        assertEquals(List.of("sub/changed-hash.txt"), plan.updated().stream().map(SyncAction::relativePath).toList());
        assertEquals("hash_changed", plan.updated().get(0).reason());
        assertEquals(List.of("orphan/old.txt"), plan.deleted().stream().map(SyncAction::relativePath).toList());
        assertEquals(List.of("same.txt"), plan.unchanged().stream().map(SyncAction::relativePath).toList());
    }

    @Test
    void applyExecutesPlanAndSecondPlanIsClean(@TempDir Path tempDir) throws IOException {
        Path src = tempDir.resolve("src");
        Path tgt = tempDir.resolve("tgt");

        write(src.resolve("a/one.txt"), "one-v2");
        write(src.resolve("b/two.txt"), "two-new");
        write(tgt.resolve("a/one.txt"), "one-v1");
        write(tgt.resolve("stale.txt"), "stale");

        SyncPlan plan = DirectoryTreeDiffSync.plan(src, tgt);
        SyncApplyResult applied = DirectoryTreeDiffSync.apply(plan);

        assertEquals(1, applied.filesAdded());
        assertEquals(1, applied.filesUpdated());
        assertEquals(1, applied.filesDeleted());
        assertEquals("one-v2", Files.readString(tgt.resolve("a/one.txt"), StandardCharsets.UTF_8));
        assertEquals("two-new", Files.readString(tgt.resolve("b/two.txt"), StandardCharsets.UTF_8));
        assertFalse(Files.exists(tgt.resolve("stale.txt")));

        SyncPlan followUp = DirectoryTreeDiffSync.plan(src, tgt);
        assertFalse(followUp.hasChanges());
        assertEquals(2, followUp.unchanged().size());
    }

    @Test
    void respectsDeleteOrphansFalseOption(@TempDir Path tempDir) throws IOException {
        Path src = tempDir.resolve("src");
        Path tgt = tempDir.resolve("tgt");

        write(src.resolve("keep.txt"), "hello");
        write(tgt.resolve("target-only.txt"), "preserve-me");

        SyncOptions options = SyncOptions.builder().deleteOrphans(false).build();
        SyncPlan plan = DirectoryTreeDiffSync.plan(src, tgt, options);

        assertTrue(plan.deleted().isEmpty());
        assertEquals(1, plan.added().size());

        DirectoryTreeDiffSync.apply(plan);
        assertTrue(Files.exists(tgt.resolve("target-only.txt")));
        assertTrue(Files.exists(tgt.resolve("keep.txt")));
    }

    @Test
    void distinguishesMetadataFastAndHybridModes(@TempDir Path tempDir) throws IOException {
        Path src = tempDir.resolve("src");
        Path tgt = tempDir.resolve("tgt");

        Path srcFile = write(src.resolve("config.json"), "{\"v\":1}");
        Path tgtFile = write(tgt.resolve("config.json"), "{\"v\":1}");

        Files.setLastModifiedTime(srcFile, FileTime.from(Instant.parse("2026-01-01T00:00:00Z")));
        Files.setLastModifiedTime(tgtFile, FileTime.from(Instant.parse("2026-06-01T00:00:00Z")));

        SyncPlan metaPlan = DirectoryTreeDiffSync.plan(src, tgt, SyncOptions.byMetadata());
        assertEquals(1, metaPlan.updated().size());
        assertEquals("mtime_changed", metaPlan.updated().get(0).reason());

        SyncPlan hybridPlan = DirectoryTreeDiffSync.plan(
                src, tgt, SyncOptions.builder().mode(SyncMode.HYBRID).build());
        assertFalse(hybridPlan.hasChanges());
        assertEquals(1, hybridPlan.unchanged().size());
    }

    @Test
    void supportsPathFilterToExcludeIgnoredFiles(@TempDir Path tempDir) throws IOException {
        Path src = tempDir.resolve("src");
        Path tgt = tempDir.resolve("tgt");

        write(src.resolve("app.jar"), "binary");
        write(src.resolve("debug.tmp"), "temp-data");
        write(tgt.resolve("cache.tmp"), "old-temp");

        SyncOptions options = SyncOptions.builder()
                .pathFilter(rel -> !rel.endsWith(".tmp"))
                .build();

        SyncPlan plan = DirectoryTreeDiffSync.plan(src, tgt, options);
        assertEquals(1, plan.actions().size());
        assertEquals("app.jar", plan.added().get(0).relativePath());
    }

    @Test
    void handlesMissingTargetDirectoryAndRejectsMissingSource(@TempDir Path tempDir) throws IOException {
        Path src = tempDir.resolve("src");
        Path missingTarget = tempDir.resolve("new-target");
        write(src.resolve("readme.md"), "# Hello");

        SyncPlan plan = DirectoryTreeDiffSync.plan(src, missingTarget);
        assertEquals(1, plan.added().size());

        DirectoryTreeDiffSync.apply(plan);
        assertEquals("# Hello", Files.readString(missingTarget.resolve("readme.md"), StandardCharsets.UTF_8));

        assertThrows(IOException.class, () -> DirectoryTreeDiffSync.plan(tempDir.resolve("does-not-exist"), missingTarget));
    }

    private static Path write(Path path, String content) throws IOException {
        Files.createDirectories(path.getParent());
        return Files.writeString(path, content, StandardCharsets.UTF_8);
    }
}
