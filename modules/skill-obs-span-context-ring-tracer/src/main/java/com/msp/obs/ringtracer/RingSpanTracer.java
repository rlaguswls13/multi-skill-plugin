package com.msp.obs.ringtracer;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Lightweight thread-safe in-memory ring-buffer distributed span collector.
 *
 * <p>Supports bounded-capacity FIFO eviction, trace lookup, active parent-child span creation,
 * and ASCII span tree rendering.</p>
 */
public final class RingSpanTracer {

    private final TraceSpan[] buffer;
    private final Clock clock;
    private final AtomicLong idSequence = new AtomicLong(1L);

    private int head;
    private int count;
    private long evictedCount;

    public RingSpanTracer(int capacity) {
        this(capacity, Clock.systemUTC());
    }

    public RingSpanTracer(int capacity, Clock clock) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be > 0, got: " + capacity);
        }
        this.buffer = new TraceSpan[capacity];
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public ActiveSpan startSpan(String name) {
        String traceId = String.format("%032x", idSequence.getAndIncrement());
        String spanId = String.format("%016x", idSequence.getAndIncrement());
        return new ActiveSpan(this, traceId, spanId, null, name, clock.millis());
    }

    public ActiveSpan startChildSpan(ActiveSpan parent, String name) {
        Objects.requireNonNull(parent, "parent span must not be null");
        String spanId = String.format("%016x", idSequence.getAndIncrement());
        return new ActiveSpan(this, parent.traceId(), spanId, parent.spanId(), name, clock.millis());
    }

    public synchronized void record(TraceSpan span) {
        Objects.requireNonNull(span, "span must not be null");
        if (count == buffer.length) {
            buffer[head] = span;
            head = (head + 1) % buffer.length;
            evictedCount++;
        } else {
            int tail = (head + count) % buffer.length;
            buffer[tail] = span;
            count++;
        }
    }

    public synchronized List<TraceSpan> recentSpans() {
        List<TraceSpan> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            result.add(buffer[(head + i) % buffer.length]);
        }
        return List.copyOf(result);
    }

    public synchronized List<TraceSpan> findByTraceId(String traceId) {
        if (traceId == null || traceId.isBlank()) {
            return List.of();
        }
        List<TraceSpan> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            TraceSpan span = buffer[(head + i) % buffer.length];
            if (traceId.equals(span.traceId())) {
                result.add(span);
            }
        }
        return List.copyOf(result);
    }

    public String renderAsciiTree(String traceId) {
        List<TraceSpan> spans = findByTraceId(traceId);
        if (spans.isEmpty()) {
            return "(no spans for traceId=" + traceId + ")";
        }

        Map<String, TraceSpan> byId = new HashMap<>(spans.size() * 2);
        for (TraceSpan span : spans) {
            byId.put(span.spanId(), span);
        }

        Map<String, List<TraceSpan>> childrenByParent = new HashMap<>();
        List<TraceSpan> roots = new ArrayList<>();

        for (TraceSpan span : spans) {
            String parentId = span.parentSpanId();
            if (parentId == null || !byId.containsKey(parentId) || parentId.equals(span.spanId())) {
                roots.add(span);
            } else {
                childrenByParent.computeIfAbsent(parentId, k -> new ArrayList<>()).add(span);
            }
        }

        StringBuilder sb = new StringBuilder();
        Set<String> visited = new HashSet<>();
        for (int i = 0; i < roots.size(); i++) {
            if (i > 0) {
                sb.append('\n');
            }
            appendNode(sb, roots.get(i), "", true, true, childrenByParent, visited);
        }
        return sb.toString();
    }

    private void appendNode(
            StringBuilder sb,
            TraceSpan span,
            String prefix,
            boolean isRoot,
            boolean isLast,
            Map<String, List<TraceSpan>> childrenByParent,
            Set<String> visited
    ) {
        if (!isRoot) {
            sb.append('\n').append(prefix).append(isLast ? "└── " : "├── ");
        }
        sb.append(span.name())
                .append(" [").append(span.durationMillis()).append("ms]");
        if (span.error()) {
            sb.append(" [ERROR]");
        }
        sb.append(" (span=").append(span.spanId()).append(')');

        if (!visited.add(span.spanId())) {
            return;
        }

        List<TraceSpan> children = childrenByParent.getOrDefault(span.spanId(), List.of());
        String childPrefix = isRoot ? "" : prefix + (isLast ? "    " : "│   ");
        for (int i = 0; i < children.size(); i++) {
            appendNode(sb, children.get(i), childPrefix, false, i == children.size() - 1, childrenByParent, visited);
        }
    }

    public synchronized int size() {
        return count;
    }

    public int capacity() {
        return buffer.length;
    }

    public synchronized long evictedCount() {
        return evictedCount;
    }

    public synchronized void clear() {
        for (int i = 0; i < buffer.length; i++) {
            buffer[i] = null;
        }
        head = 0;
        count = 0;
        evictedCount = 0;
    }

    long currentTimeMillis() {
        return clock.millis();
    }
}
