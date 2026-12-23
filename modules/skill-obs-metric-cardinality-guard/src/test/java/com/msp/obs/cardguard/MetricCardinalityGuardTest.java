package com.msp.obs.cardguard;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetricCardinalityGuardTest {

    @Test
    void enforcesMaxSeriesPerMetricAndAllowsExisting() {
        var g = new MetricCardinalityGuard(2, 64);
        assertTrue(g.admit("http_req", Map.of("route", "/a")).allowed());
        assertTrue(g.admit("http_req", Map.of("route", "/b")).allowed());
        assertTrue(g.admit("http_req", Map.of("route", "/a")).allowed());
        var denied = g.admit("http_req", Map.of("route", "/c"));
        assertFalse(denied.allowed());
        assertEquals("CARDINALITY_LIMIT_EXCEEDED", denied.reason());
        assertEquals(1L, g.rejectedCount());
    }

    @Test
    void rejectsOverlongLabelValues() {
        var g = new MetricCardinalityGuard(10, 5);
        var res = g.admit("m", Map.of("id", "123456"));
        assertFalse(res.allowed());
        assertTrue(res.reason().startsWith("LABEL_VALUE_TOO_LONG"));
    }

    @Test
    void isolatesCardinalityPerMetricName() {
        var g = new MetricCardinalityGuard(1, 32);
        assertTrue(g.admit("m1", Map.of("k", "v")).allowed());
        assertTrue(g.admit("m2", Map.of("k", "v")).allowed());
        assertEquals(1, g.seriesCount("m1"));
        assertEquals(1, g.seriesCount("m2"));
    }
}
