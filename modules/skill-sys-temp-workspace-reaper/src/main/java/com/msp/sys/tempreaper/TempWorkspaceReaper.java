package com.msp.sys.tempreaper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * TTL-based temporary workspace reaper deleting expired top-level entries under a sandbox root (Pure Java 21).
 */
public final class TempWorkspaceReaper {

    public record ReapReport(List<Path> matchedEntries, int deletedFiles, long reclaimedBytes, boolean dryRun) {
    }

    private final Clock clock;

    public TempWorkspaceReaper() {
        this(Clock.systemUTC());
    }

    public TempWorkspaceReaper(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public ReapReport reap(Path workspaceRoot, Duration maxAge, boolean dryRun) throws IOException {
        Objects.requireNonNull(workspaceRoot, "workspaceRoot");
        Objects.requireNonNull(maxAge, "maxAge");
        if (!Files.isDirectory(workspaceRoot)) {
            throw new IllegalArgumentException("Not a directory: " + workspaceRoot);
        }
        Instant cutoff = clock.instant().minus(maxAge);
        List<Path> entries;
        try (Stream<Path> list = Files.list(workspaceRoot)) {
            entries = list.sorted().toList();
        }

        List<Path> expired = new ArrayList<>();
        int deletedFiles = 0;
        long reclaimedBytes = 0;

        for (Path entry : entries) {
            Instant mtime = Files.getLastModifiedTime(entry).toInstant();
            if (mtime.isBefore(cutoff)) {
                expired.add(entry);
                if (Files.isDirectory(entry)) {
                    List<Path> subPaths;
                    try (Stream<Path> walk = Files.walk(entry)) {
                        subPaths = walk.sorted(Comparator.reverseOrder()).toList();
                    }
                    for (Path p : subPaths) {
                        if (Files.isRegularFile(p)) {
                            reclaimedBytes += Files.size(p);
                            deletedFiles++;
                        }
                        if (!dryRun) {
                            Files.deleteIfExists(p);
                        }
                    }
                } else if (Files.isRegularFile(entry)) {
                    reclaimedBytes += Files.size(entry);
                    deletedFiles++;
                    if (!dryRun) {
                        Files.deleteIfExists(entry);
                    }
                }
            }
        }
        return new ReapReport(List.copyOf(expired), deletedFiles, reclaimedBytes, dryRun);
    }
}
