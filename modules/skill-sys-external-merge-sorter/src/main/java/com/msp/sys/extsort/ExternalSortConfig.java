package com.msp.sys.extsort;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Objects;

/**
 * Configuration for {@link ExternalMergeSorter}.
 */
public record ExternalSortConfig(
        long maxChunkBytes,
        int maxLinesPerChunk,
        Comparator<String> comparator,
        Charset charset,
        Path tempDirectory,
        boolean deduplicate,
        String lineSeparator
) {
    public static final long DEFAULT_MAX_CHUNK_BYTES = 4L * 1024L * 1024L;
    public static final int DEFAULT_MAX_LINES_PER_CHUNK = Integer.MAX_VALUE;

    public ExternalSortConfig {
        if (maxChunkBytes < 64L) {
            throw new IllegalArgumentException("maxChunkBytes must be >= 64: " + maxChunkBytes);
        }
        if (maxLinesPerChunk < 1) {
            throw new IllegalArgumentException("maxLinesPerChunk must be >= 1: " + maxLinesPerChunk);
        }
        Objects.requireNonNull(comparator, "comparator must not be null");
        Objects.requireNonNull(charset, "charset must not be null");
        Objects.requireNonNull(lineSeparator, "lineSeparator must not be null");
    }

    public static ExternalSortConfig defaults() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private long maxChunkBytes = DEFAULT_MAX_CHUNK_BYTES;
        private int maxLinesPerChunk = DEFAULT_MAX_LINES_PER_CHUNK;
        private Comparator<String> comparator = Comparator.naturalOrder();
        private Charset charset = StandardCharsets.UTF_8;
        private Path tempDirectory;
        private boolean deduplicate = false;
        private String lineSeparator = "\n";

        public Builder maxChunkBytes(long maxChunkBytes) {
            this.maxChunkBytes = maxChunkBytes;
            return this;
        }

        public Builder maxLinesPerChunk(int maxLinesPerChunk) {
            this.maxLinesPerChunk = maxLinesPerChunk;
            return this;
        }

        public Builder comparator(Comparator<String> comparator) {
            this.comparator = Objects.requireNonNull(comparator, "comparator must not be null");
            return this;
        }

        public Builder charset(Charset charset) {
            this.charset = Objects.requireNonNull(charset, "charset must not be null");
            return this;
        }

        public Builder tempDirectory(Path tempDirectory) {
            this.tempDirectory = tempDirectory;
            return this;
        }

        public Builder deduplicate(boolean deduplicate) {
            this.deduplicate = deduplicate;
            return this;
        }

        public Builder lineSeparator(String lineSeparator) {
            this.lineSeparator = Objects.requireNonNull(lineSeparator, "lineSeparator must not be null");
            return this;
        }

        public ExternalSortConfig build() {
            return new ExternalSortConfig(
                    maxChunkBytes,
                    maxLinesPerChunk,
                    comparator,
                    charset,
                    tempDirectory,
                    deduplicate,
                    lineSeparator
            );
        }
    }
}
