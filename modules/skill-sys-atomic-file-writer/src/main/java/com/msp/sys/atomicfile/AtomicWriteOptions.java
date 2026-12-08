package com.msp.sys.atomicfile;

import java.util.Objects;

/**
 * Configuration options for {@link AtomicFileWriter}.
 *
 * @param fsyncFile        whether to invoke {@code FileChannel.force(true)} before replacing the target
 * @param fsyncParentDir   whether to attempt best-effort parent directory fsync after moving (ignored if unsupported by OS/FS)
 * @param createParentDirs whether to automatically create missing parent directories
 * @param tempPrefix       prefix for the sibling temporary file (must be at least 3 characters)
 * @param tempSuffix       suffix for the sibling temporary file
 */
public record AtomicWriteOptions(
        boolean fsyncFile,
        boolean fsyncParentDir,
        boolean createParentDirs,
        String tempPrefix,
        String tempSuffix
) {
    public AtomicWriteOptions {
        Objects.requireNonNull(tempPrefix, "tempPrefix must not be null");
        Objects.requireNonNull(tempSuffix, "tempSuffix must not be null");
        if (tempPrefix.length() < 3) {
            throw new IllegalArgumentException("tempPrefix must be at least 3 characters long");
        }
    }

    /**
     * Returns default crash-safe options: file fsync enabled, best-effort parent dir fsync enabled,
     * automatic parent directory creation enabled.
     */
    public static AtomicWriteOptions defaults() {
        return new AtomicWriteOptions(true, true, true, ".tmp-", ".atomic");
    }

    /**
     * Returns fast options without fsync (useful for ephemeral caches where atomicity matters more than durability).
     */
    public static AtomicWriteOptions withoutFsync() {
        return new AtomicWriteOptions(false, false, true, ".tmp-", ".atomic");
    }
}
