package com.msp.sys.dedup;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Group of 2 or more byte-identical files sharing the same size and full SHA-256 hash.
 */
public record DuplicateGroup(
        String sha256,
        long fileSizeBytes,
        List<Path> files
) {
    public DuplicateGroup {
        Objects.requireNonNull(sha256, "sha256 must not be null");
        Objects.requireNonNull(files, "files must not be null");
        if (files.size() < 2) {
            throw new IllegalArgumentException("DuplicateGroup requires at least 2 files");
        }
        files = List.copyOf(files);
    }

    /**
     * Bytes that would be freed if all duplicates except one copy were removed.
     */
    public long reclaimableBytes() {
        return fileSizeBytes * (files.size() - 1L);
    }
}
