package com.msp.obs.prometheus;

import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Thread-safe Prometheus Text Exposition Format (0.0.4) metric registry and exporter.
 * <p>
 * Supports {@link MetricType#COUNTER}, {@link MetricType#GAUGE}, and {@link MetricType#HISTOGRAM}
 * with {@code # HELP}, {@code # TYPE}, proper label/help escaping, and deterministic ordering.
 */
public final class PrometheusRegistry {

    private static final Pattern METRIC_NAME_PATTERN = Pattern.compile("^[a-zA-Z_:][a-zA-Z0-9_:]*$");
    private static final Pattern LABEL_NAME_PATTERN = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*$");

    private final ConcurrentHashMap<String, MetricFamily> families = new ConcurrentHashMap<>();

    public PrometheusRegistry registerCounter(String name, String help) {
        registerFamily(name, help, MetricType.COUNTER, null);
        return this;
    }

    public PrometheusRegistry registerGauge(String name, String help) {
        registerFamily(name, help, MetricType.GAUGE, null);
        return this;
    }

    public PrometheusRegistry registerHistogram(String name, String help, double... buckets) {
        if (buckets == null || buckets.length == 0) {
            throw new IllegalArgumentException("Histogram buckets must not be null or empty");
        }
        double[] copy = Arrays.copyOf(buckets, buckets.length);
        for (double b : copy) {
            if (!Double.isFinite(b)) {
                throw new IllegalArgumentException("Histogram bucket bound must be finite: " + b);
            }
        }
        Arrays.sort(copy);
        for (int i = 1; i < copy.length; i++) {
            if (Double.compare(copy[i - 1], copy[i]) == 0) {
                throw new IllegalArgumentException("Duplicate histogram bucket bound: " + copy[i]);
            }
        }
        registerFamily(name, help, MetricType.HISTOGRAM, copy);
        return this;
    }

    public void incCounter(String name) {
        incCounter(name, Collections.emptyMap(), 1.0);
    }

    public void incCounter(String name, double delta) {
        incCounter(name, Collections.emptyMap(), delta);
    }

    public void incCounter(String name, Map<String, String> labels, double delta) {
        if (!Double.isFinite(delta) || delta < 0.0) {
            throw new IllegalArgumentException("Counter increment must be finite and >= 0: " + delta);
        }
        MetricFamily family = requireFamily(name, MetricType.COUNTER);
        String labelKey = formatLabels(labels, false);
        synchronized (family) {
            family.scalars.merge(labelKey, delta, Double::sum);
        }
    }

    public void setGauge(String name, double value) {
        setGauge(name, Collections.emptyMap(), value);
    }

    public void setGauge(String name, Map<String, String> labels, double value) {
        MetricFamily family = requireFamily(name, MetricType.GAUGE);
        String labelKey = formatLabels(labels, false);
        synchronized (family) {
            family.scalars.put(labelKey, value);
        }
    }

    public void incGauge(String name, Map<String, String> labels, double delta) {
        if (!Double.isFinite(delta)) {
            throw new IllegalArgumentException("Gauge delta must be finite: " + delta);
        }
        MetricFamily family = requireFamily(name, MetricType.GAUGE);
        String labelKey = formatLabels(labels, false);
        synchronized (family) {
            family.scalars.merge(labelKey, delta, Double::sum);
        }
    }

    public void decGauge(String name, Map<String, String> labels, double delta) {
        if (!Double.isFinite(delta)) {
            throw new IllegalArgumentException("Gauge delta must be finite: " + delta);
        }
        incGauge(name, labels, -delta);
    }

    public void observeHistogram(String name, double value) {
        observeHistogram(name, Collections.emptyMap(), value);
    }

    public void observeHistogram(String name, Map<String, String> labels, double value) {
        if (Double.isNaN(value)) {
            throw new IllegalArgumentException("Histogram observation must not be NaN");
        }
        MetricFamily family = requireFamily(name, MetricType.HISTOGRAM);
        String labelKey = formatLabels(labels, true);
        synchronized (family) {
            HistogramState state = family.histograms.computeIfAbsent(
                    labelKey, k -> new HistogramState(family.buckets));
            state.observe(value);
        }
    }

    public boolean containsMetric(String name) {
        return name != null && families.containsKey(name);
    }

    public int metricCount() {
        return families.size();
    }

    /**
     * Exports all registered metrics in Prometheus Text Exposition Format (0.0.4)
     * with deterministic alphabetical ordering of metric families and label sets.
     */
    public String export() {
        StringBuilder sb = new StringBuilder();
        TreeMap<String, MetricFamily> sortedFamilies = new TreeMap<>(families);

        for (MetricFamily family : sortedFamilies.values()) {
            sb.append("# HELP ").append(family.name).append(' ').append(escapeHelp(family.help)).append('\n');
            sb.append("# TYPE ").append(family.name).append(' ').append(family.type.prometheusName()).append('\n');

            synchronized (family) {
                if (family.type == MetricType.COUNTER || family.type == MetricType.GAUGE) {
                    TreeMap<String, Double> sortedSamples = new TreeMap<>(family.scalars);
                    for (Map.Entry<String, Double> sample : sortedSamples.entrySet()) {
                        sb.append(family.name);
                        if (!sample.getKey().isEmpty()) {
                            sb.append('{').append(sample.getKey()).append('}');
                        }
                        sb.append(' ').append(formatValue(sample.getValue())).append('\n');
                    }
                } else if (family.type == MetricType.HISTOGRAM) {
                    TreeMap<String, HistogramState> sortedHistograms = new TreeMap<>(family.histograms);
                    for (Map.Entry<String, HistogramState> entry : sortedHistograms.entrySet()) {
                        String baseLabels = entry.getKey();
                        HistogramState state = entry.getValue();
                        for (int i = 0; i < state.buckets.length; i++) {
                            sb.append(family.name).append("_bucket{");
                            if (!baseLabels.isEmpty()) {
                                sb.append(baseLabels).append(',');
                            }
                            sb.append("le=\"").append(formatValue(state.buckets[i])).append("\"} ")
                              .append(state.cumulativeCounts[i]).append('\n');
                        }
                        sb.append(family.name).append("_bucket{");
                        if (!baseLabels.isEmpty()) {
                            sb.append(baseLabels).append(',');
                        }
                        sb.append("le=\"+Inf\"} ").append(state.count).append('\n');

                        sb.append(family.name).append("_sum");
                        if (!baseLabels.isEmpty()) {
                            sb.append('{').append(baseLabels).append('}');
                        }
                        sb.append(' ').append(formatValue(state.sum)).append('\n');

                        sb.append(family.name).append("_count");
                        if (!baseLabels.isEmpty()) {
                            sb.append('{').append(baseLabels).append('}');
                        }
                        sb.append(' ').append(state.count).append('\n');
                    }
                }
            }
        }
        return sb.toString();
    }

    private void registerFamily(String name, String help, MetricType type, double[] buckets) {
        validateMetricName(name);
        Objects.requireNonNull(help, "help must not be null");
        MetricFamily created = new MetricFamily(name, help, type, buckets);
        MetricFamily existing = families.putIfAbsent(name, created);
        if (existing != null) {
            throw new IllegalArgumentException("Metric already registered: " + name);
        }
    }

    private MetricFamily requireFamily(String name, MetricType expectedType) {
        if (name == null) {
            throw new IllegalArgumentException("Metric name must not be null");
        }
        MetricFamily family = families.get(name);
        if (family == null) {
            throw new IllegalArgumentException("Metric not registered: " + name);
        }
        if (family.type != expectedType) {
            throw new IllegalArgumentException(
                    "Metric '" + name + "' is of type " + family.type + ", expected " + expectedType);
        }
        return family;
    }

    static void validateMetricName(String name) {
        if (name == null || !METRIC_NAME_PATTERN.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid Prometheus metric name: " + name);
        }
    }

    static void validateLabelName(String labelName, boolean forbidLe) {
        if (labelName == null || !LABEL_NAME_PATTERN.matcher(labelName).matches()) {
            throw new IllegalArgumentException("Invalid Prometheus label name: " + labelName);
        }
        if (labelName.startsWith("__")) {
            throw new IllegalArgumentException("Reserved Prometheus label name: " + labelName);
        }
        if (forbidLe && "le".equals(labelName)) {
            throw new IllegalArgumentException("Label 'le' is reserved for histogram buckets");
        }
    }

    static String formatLabels(Map<String, String> labels, boolean forbidLe) {
        if (labels == null || labels.isEmpty()) {
            return "";
        }
        TreeMap<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, String> entry : labels.entrySet()) {
            validateLabelName(entry.getKey(), forbidLe);
            String val = Objects.requireNonNull(entry.getValue(),
                    "Label value must not be null for key: " + entry.getKey());
            sorted.put(entry.getKey(), val);
        }
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> entry : sorted.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append(entry.getKey()).append("=\"").append(escapeLabelValue(entry.getValue())).append('"');
        }
        return sb.toString();
    }

    static String escapeHelp(String help) {
        StringBuilder sb = new StringBuilder(help.length());
        for (int i = 0; i < help.length(); i++) {
            char c = help.charAt(i);
            if (c == '\\') {
                sb.append("\\\\");
            } else if (c == '\n') {
                sb.append("\\n");
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    static String escapeLabelValue(String value) {
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\') {
                sb.append("\\\\");
            } else if (c == '"') {
                sb.append("\\\"");
            } else if (c == '\n') {
                sb.append("\\n");
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    static String formatValue(double value) {
        if (Double.isNaN(value)) {
            return "NaN";
        }
        if (value == Double.POSITIVE_INFINITY) {
            return "+Inf";
        }
        if (value == Double.NEGATIVE_INFINITY) {
            return "-Inf";
        }
        if (value == 0.0) {
            return "0.0";
        }
        return String.format(Locale.ROOT, "%s", Double.toString(value));
    }

    private static final class MetricFamily {
        final String name;
        final String help;
        final MetricType type;
        final double[] buckets;
        final Map<String, Double> scalars = new TreeMap<>();
        final Map<String, HistogramState> histograms = new TreeMap<>();

        MetricFamily(String name, String help, MetricType type, double[] buckets) {
            this.name = name;
            this.help = help;
            this.type = type;
            this.buckets = buckets;
        }
    }

    private static final class HistogramState {
        final double[] buckets;
        final long[] cumulativeCounts;
        double sum;
        long count;

        HistogramState(double[] buckets) {
            this.buckets = buckets;
            this.cumulativeCounts = new long[buckets.length];
        }

        void observe(double value) {
            count++;
            sum += value;
            for (int i = 0; i < buckets.length; i++) {
                if (value <= buckets[i]) {
                    cumulativeCounts[i]++;
                }
            }
        }
    }
}
