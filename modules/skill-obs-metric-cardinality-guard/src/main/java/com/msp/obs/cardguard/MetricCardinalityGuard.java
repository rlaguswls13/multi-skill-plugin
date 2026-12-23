package com.msp.obs.cardguard;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Thread-safe Prometheus/OTel metric label cardinality guard preventing series explosions.
 */
public final class MetricCardinalityGuard {

    public record AdmissionResult(boolean allowed, String reason, int activeSeriesCount) {
    }

    private final int maxSeriesPerMetric;
    private final int maxLabelValueLength;
    private final ConcurrentHashMap<String, Set<String>> seriesByMetric = new ConcurrentHashMap<>();
    private final LongAdder rejected = new LongAdder();

    public MetricCardinalityGuard(int maxSeriesPerMetric, int maxLabelValueLength) {
        if (maxSeriesPerMetric <= 0 || maxLabelValueLength <= 0) {
            throw new IllegalArgumentException("Limits must be > 0");
        }
        this.maxSeriesPerMetric = maxSeriesPerMetric;
        this.maxLabelValueLength = maxLabelValueLength;
    }

    public AdmissionResult admit(String metricName, Map<String, String> labels) {
        Objects.requireNonNull(metricName, "metricName must not be null");
        Objects.requireNonNull(labels, "labels must not be null");
        for (Map.Entry<String, String> e : labels.entrySet()) {
            if (e.getValue() != null && e.getValue().length() > maxLabelValueLength) {
                rejected.increment();
                return new AdmissionResult(false, "LABEL_VALUE_TOO_LONG:" + e.getKey(), seriesCount(metricName));
            }
        }
        String fp = fingerprint(labels);
        Set<String> set = seriesByMetric.computeIfAbsent(metricName, k -> ConcurrentHashMap.newKeySet());
        if (set.contains(fp)) {
            return new AdmissionResult(true, "EXISTING_SERIES", set.size());
        }
        synchronized (set) {
            if (set.contains(fp)) {
                return new AdmissionResult(true, "EXISTING_SERIES", set.size());
            }
            if (set.size() >= maxSeriesPerMetric) {
                rejected.increment();
                return new AdmissionResult(false, "CARDINALITY_LIMIT_EXCEEDED", set.size());
            }
            set.add(fp);
            return new AdmissionResult(true, "ADMITTED", set.size());
        }
    }

    public int seriesCount(String metricName) {
        Set<String> set = seriesByMetric.get(metricName);
        return set == null ? 0 : set.size();
    }

    public long rejectedCount() {
        return rejected.sum();
    }

    private static String fingerprint(Map<String, String> labels) {
        TreeMap<String, String> sorted = new TreeMap<>(labels);
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : sorted.entrySet()) {
            sb.append(e.getKey()).append('=').append(e.getValue()).append('\0');
        }
        return sb.toString();
    }
}
