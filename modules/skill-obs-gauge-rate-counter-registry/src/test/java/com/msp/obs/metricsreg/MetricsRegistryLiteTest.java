package com.msp.obs.metricsreg;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MetricsRegistryLiteTest {

    @Test
    void tracksCountersAndGaugesAndExportsPrometheusText() {
        var reg = new MetricsRegistryLite();
        reg.incrementCounter("http_requests_total", 3);
        reg.incrementCounter("http_requests_total");
        reg.registerGauge("jvm_queue_depth", () -> 12.5);

        assertEquals(4L, reg.counterValue("http_requests_total"));
        assertEquals(12.5, reg.gaugeValue("jvm_queue_depth"), 1e-9);
        String prom = reg.exportPrometheusText();
        assertTrue(prom.contains("http_requests_total 4"));
        assertTrue(prom.contains("jvm_queue_depth 12.5"));
    }

    @Test
    void rejectsNegativeCounterDelta() {
        var reg = new MetricsRegistryLite();
        assertThrows(IllegalArgumentException.class, () -> reg.incrementCounter("c", -1));
    }

    @Test
    void returnsZeroOrNaNForUnknownMetrics() {
        var reg = new MetricsRegistryLite();
        assertEquals(0L, reg.counterValue("missing"));
        assertTrue(Double.isNaN(reg.gaugeValue("missing")));
    }
}
