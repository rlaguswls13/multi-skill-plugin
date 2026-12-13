package com.msp.sys.dedup;

/**
 * Configuration options for {@link DuplicateFileFinder}.
 *
 * @param partialHashSampleBytes number of bytes read from the head AND tail of each candidate file
 *                               during Stage 2 partial hashing (default 4096)
 * @param minFileSizeBytes       minimum file size in bytes to include in scanning (default 1, skips empty files)
 * @param followSymlinks         whether to follow symbolic links during directory traversal (default {@code false})
 */
public record DuplicateFinderOptions(
        int partialHashSampleBytes,
        long minFileSizeBytes,
        boolean followSymlinks
) {
    public static final int DEFAULT_PARTIAL_HASH_SAMPLE_BYTES = 4096;
    public static final long DEFAULT_MIN_FILE_SIZE_BYTES = 1L;

    public DuplicateFinderOptions {
        if (partialHashSampleBytes < 1) {
            throw new IllegalArgumentException("partialHashSampleBytes must be >= 1: " + partialHashSampleBytes);
        }
        if (minFileSizeBytes < 0L) {
            throw new IllegalArgumentException("minFileSizeBytes must be >= 0: " + minFileSizeBytes);
        }
    }

    public static DuplicateFinderOptions defaults() {
        return new DuplicateFinderOptions(DEFAULT_PARTIAL_HASH_SAMPLE_BYTES, DEFAULT_MIN_FILE_SIZE_BYTES, false);
    }

    public static DuplicateFinderOptions of(int partialHashSampleBytes, long minFileSizeBytes) {
        return new DuplicateFinderOptions(partialHashSampleBytes, minFileSizeBytes, false);
    }
}
