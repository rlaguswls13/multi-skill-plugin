package com.msp.cloud.backupcat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * In-memory catalog managing full and incremental backup snapshot manifests,
 * checksum metadata, and ordered restore chain resolution.
 */
public final class BackupManifestCatalog {

    public enum SnapshotType { FULL, INCREMENTAL }

    public record SnapshotManifest(
            String snapshotId,
            SnapshotType type,
            String parentSnapshotId,
            String sha256Checksum,
            long sizeBytes,
            Instant createdAt) {
        public SnapshotManifest {
            Objects.requireNonNull(snapshotId, "snapshotId must not be null");
            Objects.requireNonNull(type, "type must not be null");
            Objects.requireNonNull(sha256Checksum, "sha256Checksum must not be null");
            Objects.requireNonNull(createdAt, "createdAt must not be null");
            if (type == SnapshotType.FULL && parentSnapshotId != null) {
                throw new IllegalArgumentException("FULL snapshot must not have a parentSnapshotId");
            }
            if (type == SnapshotType.INCREMENTAL && (parentSnapshotId == null || parentSnapshotId.isBlank())) {
                throw new IllegalArgumentException("INCREMENTAL snapshot requires a parentSnapshotId");
            }
        }
    }

    private final Map<String, SnapshotManifest> manifests = new LinkedHashMap<>();

    public synchronized void register(SnapshotManifest manifest) {
        Objects.requireNonNull(manifest, "manifest must not be null");
        if (manifests.containsKey(manifest.snapshotId())) {
            throw new IllegalArgumentException("Duplicate snapshotId: " + manifest.snapshotId());
        }
        manifests.put(manifest.snapshotId(), manifest);
    }

    public synchronized List<SnapshotManifest> resolveRestoreChain(String targetSnapshotId) {
        List<SnapshotManifest> reversed = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        String currentId = targetSnapshotId;
        while (currentId != null) {
            if (!visited.add(currentId)) {
                throw new IllegalStateException("Cycle detected in snapshot chain at: " + currentId);
            }
            SnapshotManifest m = manifests.get(currentId);
            if (m == null) {
                throw new IllegalStateException("Missing snapshot in chain: " + currentId);
            }
            reversed.add(m);
            if (m.type() == SnapshotType.FULL) {
                break;
            }
            currentId = m.parentSnapshotId();
        }
        Collections.reverse(reversed);
        return List.copyOf(reversed);
    }

    public synchronized long totalRestoreBytes(String targetSnapshotId) {
        return resolveRestoreChain(targetSnapshotId).stream()
                .mapToLong(SnapshotManifest::sizeBytes)
                .sum();
    }
}
