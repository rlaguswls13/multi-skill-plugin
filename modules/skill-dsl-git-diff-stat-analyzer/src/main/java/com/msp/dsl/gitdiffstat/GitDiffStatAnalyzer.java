package com.msp.dsl.gitdiffstat;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 unified git diff parser extracting per-file additions, deletions, and total churn.
 */
public final class GitDiffStatAnalyzer {

    public record FileStat(String path, int additions, int deletions) {
        public int churn() {
            return additions + deletions;
        }
    }

    public record DiffSummary(int filesChanged, int totalAdditions, int totalDeletions, List<FileStat> files) {
    }

    private GitDiffStatAnalyzer() {
    }

    public static DiffSummary analyze(String gitDiffOutput) {
        Objects.requireNonNull(gitDiffOutput, "gitDiffOutput must not be null");
        List<FileStat> stats = new ArrayList<>();
        String currentPath = null;
        int adds = 0;
        int dels = 0;

        for (String line : gitDiffOutput.replace("\r\n", "\n").split("\n")) {
            if (line.startsWith("diff --git ")) {
                if (currentPath != null) {
                    stats.add(new FileStat(currentPath, adds, dels));
                }
                String[] parts = line.split("\\s+");
                String bPart = parts.length >= 4 ? parts[3] : "unknown";
                currentPath = bPart.startsWith("b/") ? bPart.substring(2) : bPart;
                adds = 0;
                dels = 0;
            } else if (currentPath != null) {
                if (line.startsWith("+") && !line.startsWith("+++")) {
                    adds++;
                } else if (line.startsWith("-") && !line.startsWith("---")) {
                    dels++;
                }
            }
        }
        if (currentPath != null) {
            stats.add(new FileStat(currentPath, adds, dels));
        }
        int totalAdds = stats.stream().mapToInt(FileStat::additions).sum();
        int totalDels = stats.stream().mapToInt(FileStat::deletions).sum();
        return new DiffSummary(stats.size(), totalAdds, totalDels, List.copyOf(stats));
    }
}
