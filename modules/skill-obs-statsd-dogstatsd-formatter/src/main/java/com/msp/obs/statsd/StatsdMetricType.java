package com.msp.obs.statsd;

import java.util.Arrays;

/**
 * Supported StatsD and DogStatsD metric wire types.
 */
public enum StatsdMetricType {
    COUNTER("c"),
    GAUGE("g"),
    TIMER("ms"),
    HISTOGRAM("h"),
    SET("s"),
    DISTRIBUTION("d");

    private final String code;

    StatsdMetricType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static StatsdMetricType fromCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Metric type code must not be null or blank");
        }
        return Arrays.stream(values())
                .filter(type -> type.code.equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported StatsD metric type: " + code));
    }
}
