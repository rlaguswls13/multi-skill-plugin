package com.msp.obs.prometheus;

/**
 * Supported Prometheus Text Exposition Format (0.0.4) metric types.
 */
public enum MetricType {
    COUNTER("counter"),
    GAUGE("gauge"),
    HISTOGRAM("histogram");

    private final String prometheusName;

    MetricType(String prometheusName) {
        this.prometheusName = prometheusName;
    }

    public String prometheusName() {
        return prometheusName;
    }
}
