package com.msp.sys.diskquota;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Directory tree disk usage quota watcher evaluating OK / WARNING / CRITICAL states (Pure Java 21).
 */
public final class DiskQuotaWatcher {

    public enum QuotaLevel {
        OK, WARNING, CRITICAL
    }

    public record QuotaReport(Path directory, long usedBytes, long fileCount, long quotaBytes,
                              double usageRatio, QuotaLevel level) {
        public long remainingBytes() {
            return Math.max(0L, quotaBytes - usedBytes);
        }
    }

    private final long quotaBytes;
    private final double warningRatio;
    private final double criticalRatio;

    public DiskQuotaWatcher(long quotaBytes, double warningRatio, double criticalRatio) {
        if (quotaBytes <= 0) throw new IllegalArgumentException("quotaBytes must be > 0");
        if (warningRatio <= 0 || warningRatio > criticalRatio || criticalRatio > 1.0) {
            throw new IllegalArgumentException("Ratios must satisfy 0 < warningRatio <= criticalRatio <= 1.0");
        }
        this.quotaBytes = quotaBytes;
        this.warningRatio = warningRatio;
        this.criticalRatio = criticalRatio;
    }

    public QuotaReport inspect(Path directory) throws IOException {
        Objects.requireNonNull(directory, "directory");
        if (!Files.isDirectory(directory)) {
            throw new IllegalArgumentException("Not a directory: " + directory);
        }
        long[] stats = {0L, 0L}; // [bytes, files]
        try (Stream<Path> walk = Files.walk(directory)) {
            walk.filter(Files::isRegularFile).forEach(p -> {
                try {
                    stats[0] += Files.size(p);
                    stats[1]++;
                } catch (IOException ignored) {
                    // skip transient deleted file
                }
            });
        }
        double ratio = (double) stats[0] / quotaBytes;
        QuotaLevel level = ratio >= criticalRatio ? QuotaLevel.CRITICAL
                : ratio >= warningRatio ? QuotaLevel.WARNING
                : QuotaLevel.OK;
        return new QuotaReport(directory, stats[0], stats[1], quotaBytes, ratio, level);
    }
}
