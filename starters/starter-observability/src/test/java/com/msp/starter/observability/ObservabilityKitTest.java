package com.msp.starter.observability;

import com.msp.health.HealthChecker;
import com.msp.health.HealthRegistry;
import com.msp.health.HealthReport;
import com.msp.health.HealthResult;
import com.msp.health.HealthStatus;
import com.msp.logformat.LogEvent;
import com.msp.logformat.LogLevel;
import com.msp.profiler.Profiler;
import com.msp.slowquery.SlowQueryAlert;
import com.msp.slowquery.SlowQueryTracker;
import com.msp.trace.TraceContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ObservabilityKitTest {

    @Test
    @DisplayName("Integrated observability kit facade test")
    void testObservabilityKit() throws Exception {
        // Trace
        TraceContext ctx = TraceContext.create();
        try (var scope = ObservabilityKit.openTraceScope(ctx)) {
            assertEquals(ctx.traceId(), ObservabilityKit.currentTraceId());
        }

        // Exception
        Exception inner = new IllegalArgumentException("Root");
        Exception outer = new RuntimeException("Outer", inner);
        assertSame(inner, ObservabilityKit.getRootCause(outer));

        // Profiler
        Profiler p = ObservabilityKit.startProfiler("test-job");
        try (var s = p.step("sub1")) {
            Thread.sleep(1);
        }
        p.stop();
        assertNotNull(p.printTree());

        // Structured Log
        LogEvent evt = LogEvent.builder()
                .level(LogLevel.INFO)
                .logger("TestLogger")
                .message("Hello Starter")
                .build();
        String json = ObservabilityKit.formatStructuredLog(evt);
        assertTrue(json.contains("Hello Starter"));
    }

    @Test
    @DisplayName("Restore outer trace context and clear after closing nested trace scopes")
    void testNestedTraceScopeLifecycle() throws Exception {
        assertNull(ObservabilityKit.currentTraceId());

        TraceContext outer = TraceContext.create();
        TraceContext inner = TraceContext.create();
        try (var outerScope = ObservabilityKit.openTraceScope(outer)) {
            assertEquals(outer.traceId(), ObservabilityKit.currentTraceId());
            try (var innerScope = ObservabilityKit.openTraceScope(inner)) {
                assertEquals(inner.traceId(), ObservabilityKit.currentTraceId());
            }
            assertEquals(outer.traceId(), ObservabilityKit.currentTraceId());
        }
        assertNull(ObservabilityKit.currentTraceId());
    }

    @Test
    @DisplayName("Unwrap multi-level exception chains and return single exception as its own root cause")
    void testExceptionRootCauseChains() {
        IllegalStateException root = new IllegalStateException("root-cause");
        RuntimeException middle = new RuntimeException("middle", root);
        Exception top = new Exception("top", middle);

        assertSame(root, ObservabilityKit.getRootCause(top));
        assertSame(root, ObservabilityKit.getRootCause(root));
    }

    @Test
    @DisplayName("Track slow vs fast queries and trigger listener only when threshold is exceeded")
    void testSlowQueryTrackerThresholdAndAlerts() {
        SlowQueryTracker tracker = ObservabilityKit.createSlowQueryTracker(Duration.ofMillis(100));
        List<SlowQueryAlert> alerts = new ArrayList<>();
        tracker.addListener(alerts::add);

        tracker.recordQuery("SELECT * FROM users WHERE id = 1", Duration.ofMillis(20));
        tracker.recordQuery("SELECT * FROM users WHERE id = 2", Duration.ofMillis(150));

        assertEquals(1, alerts.size());
        assertEquals(Duration.ofMillis(150), alerts.get(0).duration());

        var stats = tracker.getStats("SELECT * FROM users WHERE id = 99").orElseThrow();
        assertEquals(2L, stats.executionCount());
        assertEquals(1L, stats.slowCount());
    }

    @Test
    @DisplayName("Aggregate composite UP and DOWN health checks and serialize JSON report")
    void testHealthCheckerAggregation() {
        HealthRegistry registry = new HealthRegistry();
        registry.register("db", () -> HealthResult.up("Database reachable"));
        registry.register("cache", () -> HealthResult.down("Redis connection refused"));

        try (HealthChecker checker = ObservabilityKit.createHealthChecker(registry)) {
            HealthReport report = checker.checkAll();
            assertEquals(HealthStatus.DOWN, report.overallStatus());
            assertFalse(report.isHealthy());
            assertEquals(2, report.components().size());
            assertEquals(HealthStatus.UP, report.components().get("db").status());
            assertEquals(HealthStatus.DOWN, report.components().get("cache").status());

            String json = checker.checkAllJson(false);
            assertTrue(json.contains("\"db\""));
            assertTrue(json.contains("\"cache\""));
            assertTrue(json.contains("DOWN"));
        }
    }

    @Test
    @DisplayName("Capture multi-step profiler tree and format structured log with custom fields")
    void testProfilerStepsAndStructuredLogFields() {
        Profiler profiler = ObservabilityKit.startProfiler("checkout-api");
        try (var s1 = profiler.step("validate-cart")) {
            assertNotNull(s1);
        }
        try (var s2 = profiler.step("authorize-payment")) {
            assertNotNull(s2);
        }
        profiler.stop();

        String tree = profiler.printTree();
        assertTrue(tree.contains("checkout-api"));
        assertTrue(tree.contains("validate-cart"));
        assertTrue(tree.contains("authorize-payment"));

        LogEvent event = LogEvent.builder()
                .level(LogLevel.WARN)
                .logger("OrderService")
                .message("Inventory low")
                .context("sku", "SKU-900")
                .context("remaining", 3)
                .build();
        String formatted = ObservabilityKit.formatStructuredLog(event);
        assertTrue(formatted.contains("WARN"));
        assertTrue(formatted.contains("OrderService"));
        assertTrue(formatted.contains("Inventory low"));
        assertTrue(formatted.contains("SKU-900"));
    }
}
