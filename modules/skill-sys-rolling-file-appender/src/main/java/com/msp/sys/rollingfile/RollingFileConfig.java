package com.msp.sys.rollingfile;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Configuration for {@link RollingFileAppender}.
 *
 * @param activeFile       path to the active log file (e.g. {@code logs/app.log})
 * @param maxFileSizeBytes rollover threshold in bytes (must be {@code > 0})
 * @param maxBackups       maximum number of rotated archives to keep ({@code >= 0})
 * @param compressRotated  if {@code true}, rotated archives are GZIP-compressed ({@code .1.gz}, {@code .2.gz}, ...)
 * @param flushOnWrite     if {@code true}, flushes the output stream after each append
 */
public record RollingFileConfig(
        Path activeFile,
        long maxFileSizeBytes,
        int maxBackups,
        boolean compressRotated,
        boolean flushOnWrite
) {
    public RollingFileConfig {
        Objects.requireNonNull(activeFile, "activeFile must not be null");
        if (maxFileSizeBytes <= 0L) {
            throw new IllegalArgumentException("maxFileSizeBytes must be > 0");
        }
        if (maxBackups < 0) {
            throw new IllegalArgumentException("maxBackups must be >= 0");
        }
    }

    public static RollingFileConfig of(Path activeFile, long maxFileSizeBytes, int maxBackups) {
        return new RollingFileConfig(activeFile, maxFileSizeBytes, maxBackups, false, true);
    }

    public static RollingFileConfig compressed(Path activeFile, long maxFileSizeBytes, int maxBackups) {
        return new RollingFileConfig(activeFile, maxFileSizeBytes, maxBackups, true, true);
    }
}
