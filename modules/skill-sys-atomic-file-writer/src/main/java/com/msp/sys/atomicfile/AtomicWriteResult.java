package com.msp.sys.atomicfile;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Result of an atomic file write operation.
 *
 * @param target         normalized target file path
 * @param bytesWritten   number of bytes written to the file
 * @param atomicMoveUsed true if {@code ATOMIC_MOVE} succeeded, false if non-atomic fallback was used
 */
public record AtomicWriteResult(Path target, long bytesWritten, boolean atomicMoveUsed) {
    public AtomicWriteResult {
        Objects.requireNonNull(target, "target must not be null");
        if (bytesWritten < 0) {
            throw new IllegalArgumentException("bytesWritten must be >= 0");
        }
    }
}
