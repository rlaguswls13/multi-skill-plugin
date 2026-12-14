package com.msp.obs.histbucket;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Prometheus-compatible cumulative histogram bucket aggregator with text exposition formatter (Pure Java 21).
 */
public final class PrometheusHistogramBucket {

    private final String metricName;
    private final double[] upperBounds;
    private final long[] bucketCounts;
    private long totalCount = 0;
    private double totalSum = 0.0;

    public PrometheusHistogramBucket(String metricName, double... upperBounds) {
        this.metricName = Objects.requireNonNull(metricName, "metricName");
        if (upperBounds == null || upperBounds.length == 0) {
            throw new IllegalArgumentException("upperBounds must not be empty");
        }
        double[] copy = upperBounds.clone();
        Arrays.sort(copy);
        for (int i = 1; i < copy.length; i++) {
            if (copy[i] == copy[i - 1]) {
                throw new IllegalArgumentException("Duplicate histogram bucket boundary: " + copy[i]);
            }
        }
        this.upperBounds = copy;
        this.bucketCounts = new long[copy.length + 1]; // last slot is +Inf
    }

    public synchronized void observe(double value) {
        if (Double.isNaN(value)) throw new IllegalArgumentException("NaN value not allowed");
        totalCount++;
        totalSum += value;
        for (int i = 0; i < upperBounds.length; i++) {
            if (value <= upperBounds[i]) {
                bucketCounts[i]++;
            }
        }
        bucketCounts[upperBounds.length]++; // +Inf
    }

    public synchronized long count() { return totalCount; }
    public synchronized double sum() { return totalSum; }

    public synchronized Map<String, Long> cumulativeBuckets() {
        Map<String, Long> out = new LinkedHashMap<>();
        for (int i = 0; i < upperBounds.length; i++) {
            out.put(String.valueOf(upperBounds[i]), bucketCounts[i]);
        }
        out.put("+Inf", bucketCounts[upperBounds.length]);
        return out;
    }

    public synchronized String toPrometheusText() {
        StringBuilder sb = new StringBuilder();
        sb.append("# TYPE ").append(metricName).append(" histogram\n");
        for (int i = 0; i < upperBounds.length; i++) {
            sb.append(metricName).append("_bucket{le=\"").append(upperBounds[i]).append("\"} ")
                    .append(bucketCounts[i]).append('\n');
        }
        sb.append(metricName).append("_bucket{le=\"+Inf\"} ").append(bucketCounts[upperBounds.length]).append('\n');
        sb.append(metricName).append("_sum ").append(totalSum).append('\n');
        sb.append(metricName).append("_count ").append(totalCount).append('\n');
        return sb.toString();
    }
}
