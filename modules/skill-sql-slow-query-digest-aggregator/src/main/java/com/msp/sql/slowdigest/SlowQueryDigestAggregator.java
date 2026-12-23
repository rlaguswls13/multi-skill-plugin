package com.msp.sql.slowdigest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 SQL slow-query fingerprint normalizer and P95/total-time digest aggregator.
 */
public final class SlowQueryDigestAggregator {

    public record DigestEntry(String fingerprint, long count, long totalMillis, long maxMillis, long p95Millis) {
    }

    private static final class Bucket {
        long count;
        long total;
        long max;
        final List<Long> samples = new ArrayList<>();

        void add(long ms) {
            count++;
            total += ms;
            if (ms > max) max = ms;
            samples.add(ms);
        }

        DigestEntry toEntry(String fp) {
            List<Long> sorted = new ArrayList<>(samples);
            Collections.sort(sorted);
            int idx = (int) Math.ceil(0.95 * sorted.size()) - 1;
            idx = Math.max(0, Math.min(sorted.size() - 1, idx));
            return new DigestEntry(fp, count, total, max, sorted.get(idx));
        }
    }

    private final Map<String, Bucket> buckets = new HashMap<>();

    public synchronized void record(String sql, long elapsedMillis) {
        Objects.requireNonNull(sql, "sql must not be null");
        String fp = fingerprint(sql);
        buckets.computeIfAbsent(fp, k -> new Bucket()).add(Math.max(0L, elapsedMillis));
    }

    public synchronized List<DigestEntry> topByTotalTime(int limit) {
        return buckets.entrySet().stream()
                .map(e -> e.getValue().toEntry(e.getKey()))
                .sorted(Comparator.comparingLong(DigestEntry::totalMillis).reversed())
                .limit(Math.max(0, limit))
                .toList();
    }

    public static String fingerprint(String sql) {
        String s = sql.trim().replaceAll("\\s+", " ");
        s = s.replaceAll("'[^']*'", "?");
        s = s.replaceAll("\\b\\d+(\\.\\d+)?\\b", "?");
        return s.toLowerCase(Locale.ROOT);
    }
}
