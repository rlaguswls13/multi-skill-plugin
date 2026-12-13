package com.msp.sys.extsort;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Summary returned by {@link ExternalMergeSorter#sort(Path, Path, ExternalSortConfig)}.
 */
public record ExternalSortResult(
        long totalInputLines,
        long totalOutputLines,
        int runCount,
        Path outputFile
) {
    public ExternalSortResult {
        Objects.requireNonNull(outputFile, "outputFile must not be null");
    }
}
