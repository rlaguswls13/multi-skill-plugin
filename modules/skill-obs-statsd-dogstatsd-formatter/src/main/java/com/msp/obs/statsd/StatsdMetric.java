package com.msp.obs.statsd;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable representation of a StatsD / DogStatsD metric packet.
 */
public record StatsdMetric(
        String name,
        String value,
        StatsdMetricType type,
        Double sampleRate,
        List<String> tags
) {
    public StatsdMetric {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Metric name must not be null or blank");
        }
        if (containsForbidden(name, true)) {
            throw new IllegalArgumentException("Metric name contains illegal StatsD delimiter characters: " + name);
        }
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Metric value must not be null or blank");
        }
        if (containsForbidden(value, false)) {
            throw new IllegalArgumentException("Metric value contains illegal StatsD delimiter characters: " + value);
        }
        Objects.requireNonNull(type, "Metric type must not be null");
        if (type != StatsdMetricType.SET) {
            validateNumericValue(value, type);
        }
        if (sampleRate != null) {
            if (!Double.isFinite(sampleRate) || sampleRate <= 0.0 || sampleRate > 1.0) {
                throw new IllegalArgumentException("Sample rate must be finite and in (0.0, 1.0], got: " + sampleRate);
            }
        }
        if (tags == null || tags.isEmpty()) {
            tags = List.of();
        } else {
            List<String> cleaned = new ArrayList<>(tags.size());
            for (String tag : tags) {
                if (tag == null || tag.isBlank()) {
                    throw new IllegalArgumentException("Tag must not be null or blank");
                }
                if (tag.indexOf(',') >= 0 || tag.indexOf('|') >= 0 || tag.indexOf('\n') >= 0 || tag.indexOf('\r') >= 0) {
                    throw new IllegalArgumentException("Tag contains illegal delimiter characters: " + tag);
                }
                cleaned.add(tag);
            }
            tags = Collections.unmodifiableList(cleaned);
        }
    }

    public static StatsdMetric counter(String name, double delta, Double sampleRate, List<String> tags) {
        return new StatsdMetric(name, formatNumber(delta), StatsdMetricType.COUNTER, sampleRate, tags);
    }

    public static StatsdMetric counter(String name, long delta, List<String> tags) {
        return new StatsdMetric(name, Long.toString(delta), StatsdMetricType.COUNTER, null, tags);
    }

    public static StatsdMetric gauge(String name, double value, List<String> tags) {
        return new StatsdMetric(name, formatNumber(value), StatsdMetricType.GAUGE, null, tags);
    }

    public static StatsdMetric gaugeDelta(String name, String signedDelta, List<String> tags) {
        if (signedDelta == null || (!signedDelta.startsWith("+") && !signedDelta.startsWith("-"))) {
            throw new IllegalArgumentException("Gauge delta must start with '+' or '-': " + signedDelta);
        }
        return new StatsdMetric(name, signedDelta, StatsdMetricType.GAUGE, null, tags);
    }

    public static StatsdMetric timer(String name, double durationMs, Double sampleRate, List<String> tags) {
        return new StatsdMetric(name, formatNumber(durationMs), StatsdMetricType.TIMER, sampleRate, tags);
    }

    public static StatsdMetric histogram(String name, double value, Double sampleRate, List<String> tags) {
        return new StatsdMetric(name, formatNumber(value), StatsdMetricType.HISTOGRAM, sampleRate, tags);
    }

    public static StatsdMetric set(String name, String uniqueValue, List<String> tags) {
        return new StatsdMetric(name, uniqueValue, StatsdMetricType.SET, null, tags);
    }

    public static StatsdMetric distribution(String name, double value, Double sampleRate, List<String> tags) {
        return new StatsdMetric(name, formatNumber(value), StatsdMetricType.DISTRIBUTION, sampleRate, tags);
    }

    public static String formatNumber(double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("Numeric metric value must be finite: " + value);
        }
        if (value == 0.0) {
            return "0";
        }
        BigDecimal bd = BigDecimal.valueOf(value).stripTrailingZeros();
        return bd.toPlainString();
    }

    private static boolean containsForbidden(String text, boolean forbidColon) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '|' || c == '\n' || c == '\r' || (forbidColon && c == ':')) {
                return true;
            }
        }
        return false;
    }

    private static void validateNumericValue(String value, StatsdMetricType type) {
        try {
            double parsed = Double.parseDouble(value);
            if (!Double.isFinite(parsed)) {
                throw new IllegalArgumentException("Metric value must be finite for type " + type + ": " + value);
            }
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Metric value must be numeric for type " + type + ": " + value, ex);
        }
    }
}
