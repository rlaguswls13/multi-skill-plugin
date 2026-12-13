package com.msp.sys.dirsync;

/**
 * Comparison strategy used by {@link DirectoryTreeDiffSync}.
 */
public enum SyncMode {
    /**
     * Compares file size first, then full SHA-256 content hash.
     */
    CONTENT_HASH,

    /**
     * Compares file size and last-modified timestamp (fast metadata-only diff).
     */
    METADATA_FAST,

    /**
     * Compares file size and last-modified timestamp first; verifies SHA-256 only when timestamps differ.
     */
    HYBRID
}
