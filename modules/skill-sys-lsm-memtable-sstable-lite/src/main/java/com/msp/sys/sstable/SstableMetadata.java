package com.msp.sys.sstable;

import java.nio.file.Path;

/**
 * Structural summary of a flushed SSTable file.
 */
public record SstableMetadata(
        Path path,
        long entryCount,
        int sparseIndexEntries,
        int sparseIndexInterval,
        long fileSizeBytes
) {
}
