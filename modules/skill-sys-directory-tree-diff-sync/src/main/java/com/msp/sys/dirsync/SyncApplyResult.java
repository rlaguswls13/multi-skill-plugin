package com.msp.sys.dirsync;

/**
 * Execution summary returned by {@link DirectoryTreeDiffSync#apply(SyncPlan)}.
 */
public record SyncApplyResult(
        int filesAdded,
        int filesUpdated,
        int filesDeleted,
        long bytesCopied
) {
}
