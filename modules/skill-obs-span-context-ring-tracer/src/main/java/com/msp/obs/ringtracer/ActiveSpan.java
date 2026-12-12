package com.msp.obs.ringtracer;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * In-flight span handle created by {@link RingSpanTracer#startSpan} or {@link RingSpanTracer#startChildSpan}.
 */
public final class ActiveSpan implements AutoCloseable {

    private final RingSpanTracer tracer;
    private final String traceId;
    private final String spanId;
    private final String parentSpanId;
    private final String name;
    private final long startEpochMillis;
    private final Map<String, String> tags = new LinkedHashMap<>();
    private boolean error;
    private boolean finished;

    ActiveSpan(
            RingSpanTracer tracer,
            String traceId,
            String spanId,
            String parentSpanId,
            String name,
            long startEpochMillis
    ) {
        this.tracer = tracer;
        this.traceId = traceId;
        this.spanId = spanId;
        this.parentSpanId = parentSpanId;
        this.name = name;
        this.startEpochMillis = startEpochMillis;
    }

    public String traceId() {
        return traceId;
    }

    public String spanId() {
        return spanId;
    }

    public String parentSpanId() {
        return parentSpanId;
    }

    public String name() {
        return name;
    }

    public ActiveSpan tag(String key, String value) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Tag key must not be null or blank");
        }
        tags.put(key, value == null ? "" : value);
        return this;
    }

    public ActiveSpan markError() {
        this.error = true;
        return this;
    }

    public synchronized TraceSpan finish() {
        if (finished) {
            throw new IllegalStateException("Span already finished: " + spanId);
        }
        finished = true;
        long now = tracer.currentTimeMillis();
        long duration = Math.max(0L, now - startEpochMillis);
        TraceSpan completed = new TraceSpan(
                traceId, spanId, parentSpanId, name, startEpochMillis, duration, error, tags);
        tracer.record(completed);
        return completed;
    }

    @Override
    public void close() {
        synchronized (this) {
            if (!finished) {
                finish();
            }
        }
    }
}
