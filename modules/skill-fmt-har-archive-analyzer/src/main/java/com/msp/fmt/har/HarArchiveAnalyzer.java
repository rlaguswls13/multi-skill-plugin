package com.msp.fmt.har;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java HAR (HTTP Archive 1.2) analyzer.
 * Parses entry objects (method, url, status, time, bodySize) and computes latency/status/transfer summaries.
 */
public final class HarArchiveAnalyzer {

    public record HarEntry(String method, String url, int status, double timeMs, long bodySizeBytes) {}

    public record HarSummary(
            int totalRequests,
            int errorCount,
            double totalTimeMs,
            double maxTimeMs,
            long totalBytes,
            Map<Integer, Integer> statusCounts,
            List<HarEntry> slowestRequests
    ) {}

    private static final Pattern ENTRY_BLOCK = Pattern.compile("\\{[^{}]*\"url\"\\s*:\\s*\"([^\"]+)\"[^{}]*\\}");
    private static final Pattern METHOD_PAT = Pattern.compile("\"method\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern STATUS_PAT = Pattern.compile("\"status\"\\s*:\\s*(\\d+)");
    private static final Pattern TIME_PAT = Pattern.compile("\"time\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern SIZE_PAT = Pattern.compile("\"bodySize\"\\s*:\\s*(-?\\d+)");

    private HarArchiveAnalyzer() {
    }

    public static List<HarEntry> parseEntries(String harJson) {
        if (harJson == null || harJson.isBlank()) {
            return List.of();
        }
        List<HarEntry> out = new ArrayList<>();
        Matcher m = ENTRY_BLOCK.matcher(harJson);
        while (m.find()) {
            String block = m.group(0);
            String url = m.group(1);
            String method = extractString(METHOD_PAT, block, "GET");
            int status = (int) extractNumber(STATUS_PAT, block, 0);
            double time = extractNumber(TIME_PAT, block, 0.0);
            long size = (long) extractNumber(SIZE_PAT, block, 0);
            out.add(new HarEntry(method, url, status, time, Math.max(0L, size)));
        }
        return List.copyOf(out);
    }

    public static HarSummary analyze(List<HarEntry> entries, int topSlowest) {
        if (topSlowest <= 0) throw new IllegalArgumentException("topSlowest must be > 0");
        Map<Integer, Integer> statusCounts = new LinkedHashMap<>();
        int errors = 0;
        double totalTime = 0.0;
        double maxTime = 0.0;
        long totalBytes = 0L;

        for (HarEntry e : entries) {
            statusCounts.merge(e.status(), 1, Integer::sum);
            if (e.status() >= 400) errors++;
            totalTime += e.timeMs();
            maxTime = Math.max(maxTime, e.timeMs());
            totalBytes += e.bodySizeBytes();
        }
        List<HarEntry> slowest = entries.stream()
                .sorted(Comparator.comparingDouble(HarEntry::timeMs).reversed())
                .limit(topSlowest)
                .toList();
        return new HarSummary(entries.size(), errors, totalTime, maxTime, totalBytes, Map.copyOf(statusCounts), slowest);
    }

    private static String extractString(Pattern p, String text, String fallback) {
        Matcher m = p.matcher(text);
        return m.find() ? m.group(1) : fallback;
    }

    private static double extractNumber(Pattern p, String text, double fallback) {
        Matcher m = p.matcher(text);
        return m.find() ? Double.parseDouble(m.group(1)) : fallback;
    }
}
