package com.msp.obs.jsonlog;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Reusable {@link ThreadLocal} {@link StringBuilder} structured JSON log encoder supporting
 * ECS, GCP Cloud Logging, and Datadog schemas with RFC 8259 string escaping.
 */
public final class StructuredJsonLogEncoder {

    public static final int DEFAULT_INITIAL_BUFFER_CAPACITY = 512;
    public static final int DEFAULT_MAX_RETAINED_CAPACITY = 8192;
    private static final char[] HEX_DIGITS = "0123456789abcdef".toCharArray();

    private final LogSchema schema;
    private final int initialBufferCapacity;
    private final int maxRetainedBufferCapacity;
    private final ThreadLocal<StringBuilder> bufferHolder;

    public StructuredJsonLogEncoder(LogSchema schema) {
        this(schema, DEFAULT_INITIAL_BUFFER_CAPACITY, DEFAULT_MAX_RETAINED_CAPACITY);
    }

    public StructuredJsonLogEncoder(LogSchema schema, int initialBufferCapacity, int maxRetainedBufferCapacity) {
        this.schema = Objects.requireNonNull(schema, "schema must not be null");
        if (initialBufferCapacity <= 0) {
            throw new IllegalArgumentException("initialBufferCapacity must be > 0");
        }
        if (maxRetainedBufferCapacity < initialBufferCapacity) {
            throw new IllegalArgumentException("maxRetainedBufferCapacity must be >= initialBufferCapacity");
        }
        this.initialBufferCapacity = initialBufferCapacity;
        this.maxRetainedBufferCapacity = maxRetainedBufferCapacity;
        this.bufferHolder = ThreadLocal.withInitial(() -> new StringBuilder(initialBufferCapacity));
    }

    public LogSchema schema() {
        return schema;
    }

    public String encode(LogRecord record) {
        Objects.requireNonNull(record, "record must not be null");
        StringBuilder sb = bufferHolder.get();
        sb.setLength(0);
        try {
            encodeTo(record, sb);
            return sb.toString();
        } finally {
            if (sb.capacity() > maxRetainedBufferCapacity) {
                bufferHolder.set(new StringBuilder(initialBufferCapacity));
            } else {
                sb.setLength(0);
            }
        }
    }

    public void encodeTo(LogRecord record, StringBuilder out) {
        Objects.requireNonNull(record, "record must not be null");
        Objects.requireNonNull(out, "out must not be null");
        switch (schema) {
            case ECS -> encodeEcs(record, out);
            case GCP_CLOUD_LOGGING -> encodeGcp(record, out);
            case DATADOG -> encodeDatadog(record, out);
        }
    }

    int currentThreadBufferCapacity() {
        return bufferHolder.get().capacity();
    }

    private void encodeEcs(LogRecord r, StringBuilder out) {
        out.append('{');
        appendStringField(out, "@timestamp", r.timestamp().toString(), false);
        appendStringField(out, "log.level", r.level().ecsLevel(), true);
        if (r.loggerName() != null) {
            appendStringField(out, "log.logger", r.loggerName(), true);
        }
        if (r.threadName() != null) {
            appendStringField(out, "process.thread.name", r.threadName(), true);
        }
        if (r.serviceName() != null) {
            appendStringField(out, "service.name", r.serviceName(), true);
        }
        appendStringField(out, "message", r.message(), true);

        Map<String, String> mdc = r.mdc();
        if (!mdc.isEmpty()) {
            String traceId = firstNonNull(mdc.get("trace.id"), mdc.get("traceId"));
            String spanId = firstNonNull(mdc.get("span.id"), mdc.get("spanId"));
            if (traceId != null) {
                appendStringField(out, "trace.id", traceId, true);
            }
            if (spanId != null) {
                appendStringField(out, "span.id", spanId, true);
            }
            out.append(",\"labels\":{");
            boolean first = true;
            for (Map.Entry<String, String> entry : mdc.entrySet()) {
                appendStringField(out, entry.getKey(), entry.getValue(), !first);
                first = false;
            }
            out.append('}');
        }

        if (r.throwable() != null) {
            Throwable t = r.throwable();
            appendStringField(out, "error.type", t.getClass().getName(), true);
            if (t.getMessage() != null) {
                appendStringField(out, "error.message", t.getMessage(), true);
            }
            out.append(",\"error.stack_trace\":\"");
            appendStackTraceEscaped(out, t);
            out.append('"');
        }
        out.append('}');
    }

    private void encodeGcp(LogRecord r, StringBuilder out) {
        out.append('{');
        appendStringField(out, "timestamp", r.timestamp().toString(), false);
        appendStringField(out, "severity", r.level().gcpSeverity(), true);
        appendStringField(out, "message", r.message(), true);
        if (r.loggerName() != null) {
            appendStringField(out, "logger", r.loggerName(), true);
        }
        if (r.threadName() != null) {
            appendStringField(out, "thread", r.threadName(), true);
        }
        if (r.serviceName() != null) {
            appendStringField(out, "service", r.serviceName(), true);
        }
        if (!r.mdc().isEmpty()) {
            out.append(",\"logging.googleapis.com/labels\":{");
            boolean first = true;
            for (Map.Entry<String, String> entry : r.mdc().entrySet()) {
                appendStringField(out, entry.getKey(), entry.getValue(), !first);
                first = false;
            }
            out.append('}');
        }
        if (r.throwable() != null) {
            out.append(",\"stack_trace\":\"");
            appendStackTraceEscaped(out, r.throwable());
            out.append('"');
        }
        out.append('}');
    }

    private void encodeDatadog(LogRecord r, StringBuilder out) {
        out.append('{');
        appendStringField(out, "timestamp", r.timestamp().toString(), false);
        appendStringField(out, "status", r.level().datadogStatus(), true);
        if (r.serviceName() != null) {
            appendStringField(out, "service", r.serviceName(), true);
        }
        if (r.loggerName() != null) {
            appendStringField(out, "logger.name", r.loggerName(), true);
        }
        if (r.threadName() != null) {
            appendStringField(out, "logger.thread_name", r.threadName(), true);
        }
        appendStringField(out, "message", r.message(), true);

        Map<String, String> mdc = r.mdc();
        if (!mdc.isEmpty()) {
            String traceId = firstNonNull(mdc.get("dd.trace_id"), mdc.get("traceId"));
            String spanId = firstNonNull(mdc.get("dd.span_id"), mdc.get("spanId"));
            if (traceId != null) {
                appendStringField(out, "dd.trace_id", traceId, true);
            }
            if (spanId != null) {
                appendStringField(out, "dd.span_id", spanId, true);
            }
            out.append(",\"mdc\":{");
            boolean first = true;
            for (Map.Entry<String, String> entry : mdc.entrySet()) {
                appendStringField(out, entry.getKey(), entry.getValue(), !first);
                first = false;
            }
            out.append('}');
        }

        if (r.throwable() != null) {
            Throwable t = r.throwable();
            appendStringField(out, "error.kind", t.getClass().getName(), true);
            if (t.getMessage() != null) {
                appendStringField(out, "error.message", t.getMessage(), true);
            }
            out.append(",\"error.stack\":\"");
            appendStackTraceEscaped(out, t);
            out.append('"');
        }
        out.append('}');
    }

    private static String firstNonNull(String a, String b) {
        return a != null ? a : b;
    }

    private static void appendStringField(StringBuilder out, String key, String value, boolean leadingComma) {
        if (leadingComma) {
            out.append(',');
        }
        out.append('"');
        appendJsonEscaped(out, key);
        out.append("\":\"");
        appendJsonEscaped(out, value);
        out.append('"');
    }

    static void appendJsonEscaped(StringBuilder out, CharSequence text) {
        if (text == null) {
            return;
        }
        int len = text.length();
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append("\\u00");
                        out.append(HEX_DIGITS[(c >> 4) & 0xF]);
                        out.append(HEX_DIGITS[c & 0xF]);
                    } else {
                        out.append(c);
                    }
                }
            }
        }
    }

    private static void appendStackTraceEscaped(StringBuilder out, Throwable throwable) {
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = throwable;
        boolean isCause = false;
        while (current != null && visited.add(current)) {
            if (isCause) {
                out.append("\\nCaused by: ");
            }
            appendJsonEscaped(out, current.getClass().getName());
            if (current.getMessage() != null) {
                out.append(": ");
                appendJsonEscaped(out, current.getMessage());
            }
            for (StackTraceElement frame : current.getStackTrace()) {
                out.append("\\n\\tat ");
                appendJsonEscaped(out, frame.toString());
            }
            current = current.getCause();
            isCause = true;
        }
    }
}
