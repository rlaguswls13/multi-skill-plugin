package com.msp.cloud.backupcat;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BackupManifestCatalogTest {

    @Test
    void resolvesOrderedFullToIncrementalRestoreChain() {
        var cat = new BackupManifestCatalog();
        Instant t = Instant.parse("2026-12-01T00:00:00Z");
        cat.register(new BackupManifestCatalog.SnapshotManifest("s-full", BackupManifestCatalog.SnapshotType.FULL, null, "aaa", 1000, t));
        cat.register(new BackupManifestCatalog.SnapshotManifest("s-inc1", BackupManifestCatalog.SnapshotType.INCREMENTAL, "s-full", "bbb", 200, t.plusSeconds(60)));
        cat.register(new BackupManifestCatalog.SnapshotManifest("s-inc2", BackupManifestCatalog.SnapshotType.INCREMENTAL, "s-inc1", "ccc", 150, t.plusSeconds(120)));

        var chain = cat.resolveRestoreChain("s-inc2");
        assertEquals(List.of("s-full", "s-inc1", "s-inc2"),
                chain.stream().map(BackupManifestCatalog.SnapshotManifest::snapshotId).toList());
        assertEquals(1350L, cat.totalRestoreBytes("s-inc2"));
    }

    @Test
    void detectsBrokenParentChain() {
        var cat = new BackupManifestCatalog();
        cat.register(new BackupManifestCatalog.SnapshotManifest(
                "s-orphan", BackupManifestCatalog.SnapshotType.INCREMENTAL, "s-missing", "ddd", 50, Instant.EPOCH));
        assertThrows(IllegalStateException.class, () -> cat.resolveRestoreChain("s-orphan"));
    }

    @Test
    void validatesManifestInvariants() {
        assertThrows(IllegalArgumentException.class, () -> new BackupManifestCatalog.SnapshotManifest(
                "bad", BackupManifestCatalog.SnapshotType.FULL, "p", "x", 10, Instant.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> new BackupManifestCatalog.SnapshotManifest(
                "bad", BackupManifestCatalog.SnapshotType.INCREMENTAL, null, "x", 10, Instant.EPOCH));
    }
}
