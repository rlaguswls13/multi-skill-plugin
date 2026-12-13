package com.msp.sys.dedup;

import java.util.List;
import java.util.Objects;

/**
 * Result report produced by {@link DuplicateFileFinder#scan(java.nio.file.Path, DuplicateFinderOptions)}.
 */
public record DuplicateScanReport(
        long totalFilesScanned,
        int sizeCandidateGroups,
        int partialHashCandidateGroups,
        int fullHashesComputed,
        List<DuplicateGroup> duplicateGroups
) {
    public DuplicateScanReport {
        Objects.requireNonNull(duplicateGroups, "duplicateGroups must not be null");
        duplicateGroups = List.copyOf(duplicateGroups);
    }

    public long totalReclaimableBytes() {
        long sum = 0L;
        for (DuplicateGroup group : duplicateGroups) {
            sum += group.reclaimableBytes();
        }
        return sum;
    }

    public int totalDuplicateFiles() {
        int sum = 0;
        for (DuplicateGroup group : duplicateGroups) {
            sum += group.files().size() - 1;
        }
        return sum;
    }

    public boolean hasDuplicates() {
        return !duplicateGroups.isEmpty();
    }
}
