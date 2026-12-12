package com.msp.obs.otlp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable OpenTelemetry OTLP Span payload model.
 */
public record OtlpSpan(
        String traceId,
        String spanId,
        String parentSpanId,
        String name,
        OtlpSpanKind kind,
        long startTimeUnixNano,
        long endTimeUnixNano,
        List<OtlpAttribute> attributes,
        OtlpStatus status
) {
    public OtlpSpan {
        traceId = validateHexId(traceId, 32, "traceId");
        spanId = validateHexId(spanId, 16, "spanId");
        if (parentSpanId == null || parentSpanId.isBlank()) {
            parentSpanId = "";
        } else {
            parentSpanId = validateHexId(parentSpanId, 16, "parentSpanId");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Span name must not be null or blank");
        }
        kind = (kind == null) ? OtlpSpanKind.INTERNAL : kind;
        if (startTimeUnixNano < 0) {
            throw new IllegalArgumentException("startTimeUnixNano must be >= 0");
        }
        if (endTimeUnixNano < startTimeUnixNano) {
            throw new IllegalArgumentException("endTimeUnixNano must be >= startTimeUnixNano");
        }
        if (attributes == null || attributes.isEmpty()) {
            attributes = List.of();
        } else {
            List<OtlpAttribute> copy = new ArrayList<>(attributes.size());
            for (OtlpAttribute attr : attributes) {
                if (attr == null) {
                    throw new IllegalArgumentException("Span attribute must not be null");
                }
                copy.add(attr);
            }
            attributes = Collections.unmodifiableList(copy);
        }
        status = (status == null) ? OtlpStatus.unset() : status;
    }

    public static Builder builder() {
        return new Builder();
    }

    private static String validateHexId(String id, int expectedLength, String fieldName) {
        if (id == null || id.length() != expectedLength) {
            throw new IllegalArgumentException(fieldName + " must be a " + expectedLength + "-char hex string, got: " + id);
        }
        boolean allZero = true;
        StringBuilder normalized = new StringBuilder(expectedLength);
        for (int i = 0; i < expectedLength; i++) {
            char c = id.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
            if (!hex) {
                throw new IllegalArgumentException(fieldName + " contains non-hex character: " + id);
            }
            if (c != '0') {
                allZero = false;
            }
            normalized.append(Character.toLowerCase(c));
        }
        if (allZero) {
            throw new IllegalArgumentException(fieldName + " must not be all zeros");
        }
        return normalized.toString();
    }

    public static final class Builder {
        private String traceId;
        private String spanId;
        private String parentSpanId = "";
        private String name;
        private OtlpSpanKind kind = OtlpSpanKind.INTERNAL;
        private long startTimeUnixNano;
        private long endTimeUnixNano;
        private final List<OtlpAttribute> attributes = new ArrayList<>();
        private OtlpStatus status = OtlpStatus.unset();

        public Builder traceId(String traceId) {
            this.traceId = traceId;
            return this;
        }

        public Builder spanId(String spanId) {
            this.spanId = spanId;
            return this;
        }

        public Builder parentSpanId(String parentSpanId) {
            this.parentSpanId = parentSpanId;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder kind(OtlpSpanKind kind) {
            this.kind = kind;
            return this;
        }

        public Builder startTimeUnixNano(long startTimeUnixNano) {
            this.startTimeUnixNano = startTimeUnixNano;
            return this;
        }

        public Builder endTimeUnixNano(long endTimeUnixNano) {
            this.endTimeUnixNano = endTimeUnixNano;
            return this;
        }

        public Builder attribute(String key, String value) {
            this.attributes.add(OtlpAttribute.ofString(key, value));
            return this;
        }

        public Builder attribute(String key, long value) {
            this.attributes.add(OtlpAttribute.ofLong(key, value));
            return this;
        }

        public Builder attribute(String key, double value) {
            this.attributes.add(OtlpAttribute.ofDouble(key, value));
            return this;
        }

        public Builder attribute(String key, boolean value) {
            this.attributes.add(OtlpAttribute.ofBool(key, value));
            return this;
        }

        public Builder status(OtlpStatus status) {
            this.status = status;
            return this;
        }

        public OtlpSpan build() {
            return new OtlpSpan(
                    traceId, spanId, parentSpanId, name, kind,
                    startTimeUnixNano, endTimeUnixNano, attributes, status);
        }
    }
}
