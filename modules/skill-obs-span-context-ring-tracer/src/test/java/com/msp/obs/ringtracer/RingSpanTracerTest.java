package com.msp.obs.ringtracer;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class RingSpanTracerTest {

    @Test
    void shouldRecordAndRenderHierarchicalAsciiSpanTree() {
        RingSpanTracer tracer = new RingSpanTracer(16);
        tracer.record(TraceSpan.of("t1", "s1", null, "GET /checkout", 1000, 120, false));
        tracer.record(TraceSpan.of("t1", "s2", "s1", "auth.verify", 1005, 15, false));
        tracer.record(TraceSpan.of("t1", "s3", "s1", "payment.charge", 1020, 95, true));
        tracer.record(TraceSpan.of("t1", "s4", "s3", "stripe.http.post", 1025, 80, true));

        String tree = tracer.renderAsciiTree("t1");
        String expected = String.join("\n",
                "GET /checkout [120ms] (span=s1)",
                "├── auth.verify [15ms] (span=s2)",
                "└── payment.charge [95ms] [ERROR] (span=s3)",
                "    └── stripe.http.post [80ms] [ERROR] (span=s4)"
        );
        assertEquals(expected, tree);
    }

    @Test
    void shouldEvictOldestSpansWhenRingBufferExceedsCapacity() {
        RingSpanTracer tracer = new RingSpanTracer(3);
        tracer.record(TraceSpan.of("t1", "s1", null, "op1", 100, 10, false));
        tracer.record(TraceSpan.of("t1", "s2", "s1", "op2", 110, 10, false));
        tracer.record(TraceSpan.of("t2", "s3", null, "op3", 120, 10, false));
        tracer.record(TraceSpan.of("t2", "s4", "s3", "op4", 130, 10, false));
        tracer.record(TraceSpan.of("t3", "s5", null, "op5", 140, 10, false));

        assertEquals(3, tracer.size());
        assertEquals(2L, tracer.evictedCount());
        List<String> retainedIds = tracer.recentSpans().stream().map(TraceSpan::spanId).toList();
        assertEquals(List.of("s3", "s4", "s5"), retainedIds);
        assertTrue(tracer.findByTraceId("t1").isEmpty());
        assertEquals(2, tracer.findByTraceId("t2").size());
    }

    @Test
    void shouldPromoteOrphanedChildSpansWhenParentEvicted() {
        RingSpanTracer tracer = new RingSpanTracer(2);
        tracer.record(TraceSpan.of("t1", "root", null, "root-op", 100, 50, false));
        tracer.record(TraceSpan.of("t1", "child-a", "root", "child-op", 110, 20, false));
        tracer.record(TraceSpan.of("t1", "grandchild", "child-a", "leaf-op", 115, 5, false));

        // root was evicted; child-a becomes top-level root with grandchild nested underneath
        String tree = tracer.renderAsciiTree("t1");
        assertTrue(tree.startsWith("child-op [20ms] (span=child-a)"));
        assertTrue(tree.contains("└── leaf-op [5ms] (span=grandchild)"));
    }

    @Test
    void shouldCreateAndFinishParentChildActiveSpansWithInjectableClock() {
        AtomicLong millis = new AtomicLong(1_700_000_000_000L);
        Clock mutableClock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return Instant.ofEpochMilli(millis.get()); }
        };

        RingSpanTracer tracer = new RingSpanTracer(10, mutableClock);
        ActiveSpan root = tracer.startSpan("http.request").tag("method", "POST");
        millis.addAndGet(10);
        ActiveSpan child = tracer.startChildSpan(root, "db.insert").markError();
        millis.addAndGet(25);
        TraceSpan finishedChild = child.finish();
        millis.addAndGet(15);
        TraceSpan finishedRoot = root.finish();

        assertEquals(finishedRoot.traceId(), finishedChild.traceId());
        assertEquals(finishedRoot.spanId(), finishedChild.parentSpanId());
        assertEquals(25L, finishedChild.durationMillis());
        assertEquals(50L, finishedRoot.durationMillis());
        assertTrue(finishedChild.error());
        assertEquals("POST", finishedRoot.tags().get("method"));
    }

    @Test
    void shouldReturnFallbackMessageForUnknownTraceAndSupportClear() {
        RingSpanTracer tracer = new RingSpanTracer(4);
        assertEquals("(no spans for traceId=missing)", tracer.renderAsciiTree("missing"));

        tracer.record(TraceSpan.of("t9", "s9", null, "ping", 0, 1, false));
        assertEquals(1, tracer.size());
        tracer.clear();
        assertEquals(0, tracer.size());
        assertEquals(0L, tracer.evictedCount());
    }

    @Test
    void shouldRejectInvalidCapacityAndNegativeDuration() {
        assertThrows(IllegalArgumentException.class, () -> new RingSpanTracer(0));
        assertThrows(IllegalArgumentException.class, () -> new RingSpanTracer(-5));
        assertThrows(IllegalArgumentException.class, () ->
                TraceSpan.of("t1", "s1", null, "op", 0, -1, false));
    }
}
