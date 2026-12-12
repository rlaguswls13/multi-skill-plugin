package com.msp.obs.otlp;

import java.util.List;
import java.util.Objects;

/**
 * Zero-dependency OpenTelemetry OTLP/JSON {@code resourceSpans} serializer.
 */
public final class OtlpSpanJsonSerializer {

    public static final String DEFAULT_SCOPE_NAME = "multi-skill-plugin";
    public static final String DEFAULT_SCOPE_VERSION = "2.0.0";

    private OtlpSpanJsonSerializer() {
    }

    public static String serialize(String serviceName, List<OtlpSpan> spans) {
        return serialize(OtlpResource.ofService(serviceName), DEFAULT_SCOPE_NAME, DEFAULT_SCOPE_VERSION, spans);
    }

    public static String serialize(OtlpResource resource, List<OtlpSpan> spans) {
        return serialize(resource, DEFAULT_SCOPE_NAME, DEFAULT_SCOPE_VERSION, spans);
    }

    public static String serialize(OtlpResource resource, String scopeName, String scopeVersion, List<OtlpSpan> spans) {
        Objects.requireNonNull(resource, "resource must not be null");
        Objects.requireNonNull(spans, "spans must not be null");
        if (scopeName == null || scopeName.isBlank()) {
            throw new IllegalArgumentException("scopeName must not be null or blank");
        }
        String effectiveVersion = (scopeVersion == null) ? "" : scopeVersion;

        StringBuilder sb = new StringBuilder(256 + spans.size() * 256);
        sb.append("{\"resourceSpans\":[{\"resource\":{\"attributes\":");
        appendAttributes(sb, resource.attributes());
        sb.append("},\"scopeSpans\":[{\"scope\":{\"name\":");
        appendJsonString(sb, scopeName);
        if (!effectiveVersion.isEmpty()) {
            sb.append(",\"version\":");
            appendJsonString(sb, effectiveVersion);
        }
        sb.append("},\"spans\":[");
        for (int i = 0; i < spans.size(); i++) {
            OtlpSpan span = Objects.requireNonNull(spans.get(i), "span element must not be null");
            if (i > 0) {
                sb.append(',');
            }
            appendSpan(sb, span);
        }
        sb.append("]}]}]}");
        return sb.toString();
    }

    private static void appendSpan(StringBuilder sb, OtlpSpan span) {
        sb.append("{\"traceId\":");
        appendJsonString(sb, span.traceId());
        sb.append(",\"spanId\":");
        appendJsonString(sb, span.spanId());
        if (!span.parentSpanId().isEmpty()) {
            sb.append(",\"parentSpanId\":");
            appendJsonString(sb, span.parentSpanId());
        }
        sb.append(",\"name\":");
        appendJsonString(sb, span.name());
        sb.append(",\"kind\":").append(span.kind().code());
        sb.append(",\"startTimeUnixNano\":\"").append(span.startTimeUnixNano()).append('"');
        sb.append(",\"endTimeUnixNano\":\"").append(span.endTimeUnixNano()).append('"');
        sb.append(",\"attributes\":");
        appendAttributes(sb, span.attributes());
        sb.append(",\"status\":{\"code\":").append(span.status().code().code());
        if (!span.status().message().isEmpty()) {
            sb.append(",\"message\":");
            appendJsonString(sb, span.status().message());
        }
        sb.append("}}");
    }

    private static void appendAttributes(StringBuilder sb, List<OtlpAttribute> attributes) {
        sb.append('[');
        for (int i = 0; i < attributes.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            OtlpAttribute attr = attributes.get(i);
            sb.append("{\"key\":");
            appendJsonString(sb, attr.key());
            sb.append(",\"value\":{");
            Object val = attr.value();
            if (val instanceof String s) {
                sb.append("\"stringValue\":");
                appendJsonString(sb, s);
            } else if (val instanceof Boolean b) {
                sb.append("\"boolValue\":").append(b);
            } else if (val instanceof Integer || val instanceof Long) {
                sb.append("\"intValue\":\"").append(val).append('"');
            } else if (val instanceof Double || val instanceof Float) {
                sb.append("\"doubleValue\":").append(val);
            }
            sb.append("}}");
        }
        sb.append(']');
    }

    static void appendJsonString(StringBuilder sb, String value) {
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }
}
