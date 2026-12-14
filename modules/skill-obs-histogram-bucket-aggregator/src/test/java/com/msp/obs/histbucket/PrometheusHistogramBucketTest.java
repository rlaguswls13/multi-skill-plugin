package com.msp.obs.histbucket;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PrometheusHistogramBucketTest {

    @Test
    void accumulatesBucketCountsCumulatively() {
        var hist = new PrometheusHistogramBucket("http_request_duration_seconds", 0.1, 0.5, 1.0);
        hist.observe(0.05);
        hist.observe(0.3);
        hist.observe(0.8);
        hist.observe(2.5);

        var buckets = hist.cumulativeBuckets();
        assertEquals(1L, buckets.get("0.1"));
        assertEquals(2L, buckets.get("0.5"));
        assertEquals(3L, buckets.get("1.0"));
        assertEquals(4L, buckets.get("+Inf"));
        assertEquals(4L, hist.count());
        assertEquals(3.65, hist.sum(), 1e-9);
    }

    @Test
    void formatsValidPrometheusTextExposition() {
        var hist = new PrometheusHistogramBucket("api_latency", 10.0, 50.0);
        hist.observe(25.0);
        String text = hist.toPrometheusText();
        assertTrue(text.contains("# TYPE api_latency histogram"));
        assertTrue(text.contains("api_latency_bucket{le=\"10.0\"} 0"));
        assertTrue(text.contains("api_latency_bucket{le=\"50.0\"} 1"));
        assertTrue(text.contains("api_latency_bucket{le=\"+Inf\"} 1"));
        assertTrue(text.contains("api_latency_count 1"));
    }

    @Test
    void autoSortsUnsortedUpperBounds() {
        var hist = new PrometheusHistogramBucket("m", 100.0, 10.0, 50.0);
        hist.observe(20.0);
        assertEquals(0L, hist.cumulativeBuckets().get("10.0"));
        assertEquals(1L, hist.cumulativeBuckets().get("50.0"));
    }

    @Test
    void rejectsDuplicateBoundsOrEmptyBounds() {
        assertThrows(IllegalArgumentException.class, () -> new PrometheusHistogramBucket("m", 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new PrometheusHistogramBucket("m"));
    }

    @Test
    void rejectsNaNObservation() {
        var hist = new PrometheusHistogramBucket("m", 1.0);
        assertThrows(IllegalArgumentException.class, () -> hist.observe(Double.NaN));
    }
}
