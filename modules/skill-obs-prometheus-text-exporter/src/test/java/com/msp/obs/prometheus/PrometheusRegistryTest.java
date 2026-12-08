package com.msp.obs.prometheus;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PrometheusRegistryTest {

    @Test
    void shouldExportCounterWithLabelsAndDeterministicOrdering() {
        PrometheusRegistry registry = new PrometheusRegistry();
        registry.registerCounter("http_requests_total", "Total HTTP requests");

        Map<String, String> labels1 = new LinkedHashMap<>();
        labels1.put("status", "200");
        labels1.put("method", "GET");
        registry.incCounter("http_requests_total", labels1, 3.0);
        registry.incCounter("http_requests_total", Map.of("method", "GET", "status", "200"), 2.0);
        registry.incCounter("http_requests_total", Map.of("method", "POST", "status", "201"), 1.0);

        String expected = """
                # HELP http_requests_total Total HTTP requests
                # TYPE http_requests_total counter
                http_requests_total{method="GET",status="200"} 5.0
                http_requests_total{method="POST",status="201"} 1.0
                """;
        assertEquals(expected, registry.export());
    }

    @Test
    void shouldExportGaugeWithIncDecAndSpecialFloatValues() {
        PrometheusRegistry registry = new PrometheusRegistry();
        registry.registerGauge("memory_usage_bytes", "Current memory usage");
        registry.setGauge("memory_usage_bytes", Map.of("pool", "heap"), 1024.0);
        registry.incGauge("memory_usage_bytes", Map.of("pool", "heap"), 256.0);
        registry.decGauge("memory_usage_bytes", Map.of("pool", "heap"), 80.0);
        registry.setGauge("memory_usage_bytes", Map.of("pool", "nan_test"), Double.NaN);
        registry.setGauge("memory_usage_bytes", Map.of("pool", "pos_inf"), Double.POSITIVE_INFINITY);
        registry.setGauge("memory_usage_bytes", Map.of("pool", "neg_inf"), Double.NEGATIVE_INFINITY);

        String output = registry.export();
        assertTrue(output.contains("# TYPE memory_usage_bytes gauge\n"));
        assertTrue(output.contains("memory_usage_bytes{pool=\"heap\"} 1200.0\n"));
        assertTrue(output.contains("memory_usage_bytes{pool=\"nan_test\"} NaN\n"));
        assertTrue(output.contains("memory_usage_bytes{pool=\"pos_inf\"} +Inf\n"));
        assertTrue(output.contains("memory_usage_bytes{pool=\"neg_inf\"} -Inf\n"));
    }

    @Test
    void shouldExportHistogramWithCumulativeBucketsSumAndCount() {
        PrometheusRegistry registry = new PrometheusRegistry();
        registry.registerHistogram("http_duration_seconds", "Request duration", 0.5, 0.1, 1.0);

        Map<String, String> labels = Map.of("endpoint", "/api/orders");
        registry.observeHistogram("http_duration_seconds", labels, 0.05);
        registry.observeHistogram("http_duration_seconds", labels, 0.35);
        registry.observeHistogram("http_duration_seconds", labels, 1.50);

        String expected = """
                # HELP http_duration_seconds Request duration
                # TYPE http_duration_seconds histogram
                http_duration_seconds_bucket{endpoint="/api/orders",le="0.1"} 1
                http_duration_seconds_bucket{endpoint="/api/orders",le="0.5"} 2
                http_duration_seconds_bucket{endpoint="/api/orders",le="1.0"} 2
                http_duration_seconds_bucket{endpoint="/api/orders",le="+Inf"} 3
                http_duration_seconds_sum{endpoint="/api/orders"} 1.9
                http_duration_seconds_count{endpoint="/api/orders"} 3
                """;
        assertEquals(expected, registry.export());
    }

    @Test
    void shouldEscapeHelpAndLabelValuesProperly() {
        PrometheusRegistry registry = new PrometheusRegistry();
        registry.registerCounter("escaped_metric", "Line1\nPath C:\\temp");
        registry.incCounter("escaped_metric", Map.of("msg", "hello \"world\"\nC:\\dir"), 1.0);

        String output = registry.export();
        assertTrue(output.contains("# HELP escaped_metric Line1\\nPath C:\\\\temp\n"));
        assertTrue(output.contains("escaped_metric{msg=\"hello \\\"world\\\"\\nC:\\\\dir\"} 1.0\n"));
    }

    @Test
    void shouldSortMultipleMetricFamiliesAlphabetically() {
        PrometheusRegistry registry = new PrometheusRegistry();
        registry.registerGauge("z_metric", "Z help");
        registry.registerCounter("a_metric", "A help");
        registry.setGauge("z_metric", 42.0);
        registry.incCounter("a_metric");

        String output = registry.export();
        assertTrue(output.indexOf("# HELP a_metric") < output.indexOf("# HELP z_metric"));
        assertEquals(2, registry.metricCount());
        assertTrue(registry.containsMetric("a_metric"));
    }

    @Test
    void shouldRejectInvalidMetricNamesLabelsAndNegativeCounters() {
        PrometheusRegistry registry = new PrometheusRegistry();
        assertThrows(IllegalArgumentException.class, () -> registry.registerCounter("123_invalid", "bad"));
        assertThrows(IllegalArgumentException.class, () -> registry.registerHistogram("h", "help"));
        assertThrows(IllegalArgumentException.class, () -> registry.registerHistogram("h", "help", 0.5, 0.5));

        registry.registerCounter("valid_counter", "ok");
        assertThrows(IllegalArgumentException.class, () -> registry.registerGauge("valid_counter", "dup"));
        assertThrows(IllegalArgumentException.class, () -> registry.incCounter("valid_counter", -1.0));
        assertThrows(IllegalArgumentException.class,
                () -> registry.incCounter("valid_counter", Map.of("__reserved", "x"), 1.0));
        assertThrows(IllegalArgumentException.class, () -> registry.setGauge("valid_counter", 1.0));

        registry.registerHistogram("valid_hist", "ok", 0.1, 1.0);
        assertThrows(IllegalArgumentException.class,
                () -> registry.observeHistogram("valid_hist", Map.of("le", "0.1"), 0.05));
    }
}
