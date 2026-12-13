package com.msp.sys.dirsync;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * Options controlling how {@link DirectoryTreeDiffSync} compares trees and generates a {@link SyncPlan}.
 */
public record SyncOptions(
        SyncMode mode,
        boolean deleteOrphans,
        boolean preserveTimestamps,
        Predicate<String> pathFilter
) {
    public SyncOptions {
        Objects.requireNonNull(mode, "mode must not be null");
        Objects.requireNonNull(pathFilter, "pathFilter must not be null");
    }

    public static SyncOptions defaults() {
        return new SyncOptions(SyncMode.CONTENT_HASH, true, true, p -> true);
    }

    public static SyncOptions byHash() {
        return defaults();
    }

    public static SyncOptions byMetadata() {
        return new SyncOptions(SyncMode.METADATA_FAST, true, true, p -> true);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private SyncMode mode = SyncMode.CONTENT_HASH;
        private boolean deleteOrphans = true;
        private boolean preserveTimestamps = true;
        private Predicate<String> pathFilter = p -> true;

        public Builder mode(SyncMode mode) {
            this.mode = Objects.requireNonNull(mode, "mode must not be null");
            return this;
        }

        public Builder deleteOrphans(boolean deleteOrphans) {
            this.deleteOrphans = deleteOrphans;
            return this;
        }

        public Builder preserveTimestamps(boolean preserveTimestamps) {
            this.preserveTimestamps = preserveTimestamps;
            return this;
        }

        public Builder pathFilter(Predicate<String> pathFilter) {
            this.pathFilter = Objects.requireNonNull(pathFilter, "pathFilter must not be null");
            return this;
        }

        public SyncOptions build() {
            return new SyncOptions(mode, deleteOrphans, preserveTimestamps, pathFilter);
        }
    }
}
