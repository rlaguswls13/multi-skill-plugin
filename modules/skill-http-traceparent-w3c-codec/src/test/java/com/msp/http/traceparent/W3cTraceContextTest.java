package com.msp.http.traceparent;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class W3cTraceContextTest {

    private static final String SAMPLE_TP = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";

    @Test
    void parseValidTraceParentAndFormatRoundTrip() {
        TraceParent tp = TraceParent.parse(SAMPLE_TP);

        assertEquals("00", tp.version());
        assertEquals("4bf92f3577b34da6a3ce929d0e0e4736", tp.traceId());
        assertEquals("00f067aa0ba902b7", tp.parentId());
        assertTrue(tp.isSampled());
        assertEquals(SAMPLE_TP, tp.toHeaderValue());
        assertTrue(TraceParent.isValid(SAMPLE_TP));
    }

    @Test
    void rejectInvalidTraceParentValues() {
        assertFalse(TraceParent.isValid("00-00000000000000000000000000000000-00f067aa0ba902b7-01"));
        assertFalse(TraceParent.isValid("00-4bf92f3577b34da6a3ce929d0e0e4736-0000000000000000-01"));
        assertFalse(TraceParent.isValid("ff-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01"));
        assertFalse(TraceParent.isValid("00-4BF92F3577B34DA6A3CE929D0E0E4736-00f067aa0ba902b7-01"));
        assertFalse(TraceParent.isValid("00-short-00f067aa0ba902b7-01"));
        assertThrows(IllegalArgumentException.class, () -> TraceParent.parse(null));
    }

    @Test
    void generateAndDeriveChildSpan() {
        TraceParent root = TraceParent.generate(true);
        assertTrue(TraceParent.isValid(root.toHeaderValue()));
        assertTrue(root.isSampled());

        TraceParent child = root.createChild();
        assertEquals(root.traceId(), child.traceId());
        assertNotEquals(root.parentId(), child.parentId());
        assertTrue(child.isSampled());

        TraceParent unsampledChild = root.createChild(false);
        assertEquals(root.traceId(), unsampledChild.traceId());
        assertFalse(unsampledChild.isSampled());
    }

    @Test
    void parseAndMutateTraceStatePromotesUpdatedKeyToFront() {
        TraceState state = TraceState.parse("rojo=00f067aa0ba902b7, congo=t61rcWkgMzE, tenant1@vendor=abc");

        assertEquals(3, state.size());
        assertEquals("00f067aa0ba902b7", state.get("rojo").orElseThrow());
        assertEquals("abc", state.get("tenant1@vendor").orElseThrow());

        TraceState updated = state.put("congo", "newval");
        assertEquals(List.of("congo", "rojo", "tenant1@vendor"), List.copyOf(updated.entries().keySet()));
        assertEquals("congo=newval,rojo=00f067aa0ba902b7,tenant1@vendor=abc", updated.toHeaderValue());

        TraceState removed = updated.remove("rojo");
        assertEquals(2, removed.size());
        assertTrue(removed.get("rojo").isEmpty());
    }

    @Test
    void traceStateRejectsInvalidKeysValuesAndExceedingMaxMembers() {
        assertThrows(IllegalArgumentException.class, () -> TraceState.parse("UPPER=val"));
        assertThrows(IllegalArgumentException.class, () -> TraceState.parse("key=bad=val"));
        assertThrows(IllegalArgumentException.class, () -> TraceState.empty().put("key", "trailing "));

        TraceState full = TraceState.empty();
        for (int i = 0; i < 35; i++) {
            full = full.put("vendor" + i, "v" + i);
        }
        assertEquals(TraceState.MAX_MEMBERS, full.size());
        assertTrue(full.get("vendor34").isPresent());
        assertTrue(full.get("vendor0").isEmpty());
    }

    @Test
    void traceContextEndToEndPropagation() {
        TraceContext incoming = TraceContext.parse(SAMPLE_TP, "rojo=123");
        TraceContext downstream = incoming.createChild().withState("msp", "gw-01");

        assertEquals(incoming.traceParent().traceId(), downstream.traceParent().traceId());
        assertNotEquals(incoming.traceParent().parentId(), downstream.traceParent().parentId());
        assertEquals("msp=gw-01,rojo=123", downstream.traceState().toHeaderValue());
    }
}
