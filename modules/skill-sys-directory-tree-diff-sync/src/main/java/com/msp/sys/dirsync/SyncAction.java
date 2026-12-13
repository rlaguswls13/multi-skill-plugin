package com.msp.sys.dirsync;

import java.util.Objects;

/**
 * Single file-level entry in a {@link SyncPlan}.
 *
 * @param type         action type ({@code ADD}, {@code UPDATE}, {@code DELETE}, {@code UNCHANGED})
 * @param relativePath forward-slash ({@code /}) normalized relative path within the directory tree
 * @param sourceSize   source file size in bytes, or {@code -1} for {@link SyncActionType#DELETE}
 * @param targetSize   target file size in bytes, or {@code -1} for {@link SyncActionType#ADD}
 * @param reason       machine-readable reason code (e.g. {@code new_file}, {@code hash_changed}, {@code identical})
 */
public record SyncAction(
        SyncActionType type,
        String relativePath,
        long sourceSize,
        long targetSize,
        String reason
) {
    public SyncAction {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(relativePath, "relativePath must not be null");
        Objects.requireNonNull(reason, "reason must not be null");
    }
}
