package com.msp.obs.otlp;

import java.util.Objects;

/**
 * Typed OpenTelemetry OTLP KeyValue attribute supporting String, Boolean, Long/Integer, and Double/Float.
 */
public record OtlpAttribute(String key, Object value) {

    public OtlpAttribute {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Attribute key must not be null or blank");
        }
        Objects.requireNonNull(value, "Attribute value must not be null");
        if (!(value instanceof String
                || value instanceof Boolean
                || value instanceof Integer
                || value instanceof Long
                || value instanceof Double
                || value instanceof Float)) {
            throw new IllegalArgumentException("Unsupported OTLP attribute value type: " + value.getClass().getName());
        }
        if (value instanceof Double d && !Double.isFinite(d)) {
            throw new IllegalArgumentException("Double attribute value must be finite: " + d);
        }
        if (value instanceof Float f && !Float.isFinite(f)) {
            throw new IllegalArgumentException("Float attribute value must be finite: " + f);
        }
    }

    public static OtlpAttribute ofString(String key, String value) {
        return new OtlpAttribute(key, value);
    }

    public static OtlpAttribute ofLong(String key, long value) {
        return new OtlpAttribute(key, value);
    }

    public static OtlpAttribute ofDouble(String key, double value) {
        return new OtlpAttribute(key, value);
    }

    public static OtlpAttribute ofBool(String key, boolean value) {
        return new OtlpAttribute(key, value);
    }
}
