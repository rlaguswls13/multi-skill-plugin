package com.msp.starter.obsdiag;

import com.msp.obs.apdex.ApdexCalculator;
import com.msp.obs.apdex.ApdexRating;
import com.msp.obs.apdex.ApdexReport;
import com.msp.obs.auditchain.AuditEntry;
import com.msp.obs.auditchain.AuditTrailHashChain;
import com.msp.obs.auditchain.ChainVerificationResult;
import com.msp.obs.clfparser.AccessLogEntry;
import com.msp.obs.clfparser.LogFormat;
import com.msp.obs.excfingerprint.ExceptionFingerprint;
import com.msp.obs.prometheus.PrometheusRegistry;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ObservabilityDiagKitTest {

    @Test
    void shouldExportPrometheusMetricsViaKit() {
        PrometheusRegistry registry = ObservabilityDiagKit.newPrometheusRegistry();
        registry.registerCounter("api_calls_total", "Total API calls");
        registry.registerHistogram("api_latency_sec", "Latency", 0.1, 0.5);

        registry.incCounter("api_calls_total", Map.of("service", "checkout"), 4.0);
        registry.observeHistogram("api_latency_sec", Map.of("service", "checkout"), 0.08);
        registry.observeHistogram("api_latency_sec", Map.of("service", "checkout"), 0.25);

        String text = registry.export();
        assertTrue(text.contains("# TYPE api_calls_total counter"));
        assertTrue(text.contains("api_calls_total{service=\"checkout\"} 4.0"));
        assertTrue(text.contains("api_latency_sec_bucket{service=\"checkout\",le=\"+Inf\"} 2"));
    }

    @Test
    void shouldCalculateApdexScoreAndRatingViaKit() {
        ApdexReport report = ObservabilityDiagKit.calculateApdex(200.0, 50, 120, 180, 400, 900);
        // 3 satisfied, 1 tolerating, 1 frustrated => (3 + 0.5) / 5 = 0.70 (FAIR)
        assertEquals(0.70, report.score(), 1e-9);
        assertEquals(ApdexRating.FAIR, report.rating());
    }

    @Test
    void shouldAppendAndDetectTamperingInAuditChainViaKit() {
        AuditTrailHashChain chain = ObservabilityDiagKit.newAuditChain();
        chain.append(Instant.parse("2026-12-08T10:00:00Z"), "sre-bot", "SCALE_UP", "replicas=5");
        chain.append(Instant.parse("2026-12-08T10:05:00Z"), "sre-bot", "ALERT_ACK", "id=42");

        assertTrue(ObservabilityDiagKit.verifyAuditChain(chain.entries()).valid());

        List<AuditEntry> tampered = new ArrayList<>(chain.entries());
        AuditEntry second = tampered.get(1);
        tampered.set(1, new AuditEntry(
                second.index(), second.timestamp(), second.actor(), second.action(),
                "id=999", second.previousHash(), second.hash()));

        ChainVerificationResult result = ObservabilityDiagKit.verifyAuditChain(tampered);
        assertFalse(result.valid());
        assertEquals(1, result.tamperedIndex());
    }

    @Test
    void shouldGroupSimilarExceptionsByFingerprintViaKit() {
        RuntimeException ex1 = new RuntimeException("Timeout calling 10.20.30.1 for order 550e8400-e29b-41d4-a716-446655440000");
        RuntimeException ex2 = new RuntimeException("Timeout calling 10.20.30.2 for order 123e4567-e89b-12d3-a456-426614174000");
        StackTraceElement[] trace = {
                new StackTraceElement("com.acme.gateway.PaymentClient", "charge", "PaymentClient.java", 88)
        };
        ex1.setStackTrace(trace);
        ex2.setStackTrace(trace);

        ExceptionFingerprint fp1 = ObservabilityDiagKit.fingerprintException(ex1);
        ExceptionFingerprint fp2 = ObservabilityDiagKit.fingerprintException(ex2);

        assertEquals(fp1.fingerprintHex(), fp2.fingerprintHex());
        assertEquals("Timeout calling <IP> for order <UUID>",
                ObservabilityDiagKit.normalizeExceptionMessage(ex1.getMessage()));
    }

    @Test
    void shouldParseCommonAndCombinedAccessLogsViaKit() {
        List<AccessLogEntry> entries = ObservabilityDiagKit.parseAccessLogs(List.of(
                "198.51.100.10 - - [08/Dec/2026:12:00:00 +0000] \"GET /health HTTP/1.1\" 200 15",
                "198.51.100.11 - ops [08/Dec/2026:12:00:01 +0000] \"POST /api/pay HTTP/1.1\" 502 128 \"https://app.example.com\" \"Mozilla/5.0\""
        ));

        assertEquals(2, entries.size());
        assertEquals(LogFormat.COMMON, entries.get(0).format());
        assertEquals(LogFormat.COMBINED, entries.get(1).format());
        assertEquals(502, entries.get(1).statusCode());
        assertTrue(ObservabilityDiagKit.tryParseAccessLog("corrupt-line").isEmpty());
    }

    @Test
    void shouldRunEndToEndSreObservabilityPipeline() {
        // 1. Parse access logs
        List<AccessLogEntry> logs = ObservabilityDiagKit.parseAccessLogs(List.of(
                "10.0.0.1 - - [08/Dec/2026:15:00:00 +0000] \"GET /api/items HTTP/1.1\" 200 1024",
                "10.0.0.2 - - [08/Dec/2026:15:00:01 +0000] \"GET /api/items HTTP/1.1\" 500 256"
        ));

        // 2. Feed into Prometheus & Apdex
        PrometheusRegistry registry = ObservabilityDiagKit.newPrometheusRegistry()
                .registerCounter("edge_http_requests_total", "Edge HTTP requests")
                .registerGauge("edge_apdex_score", "Current Apdex score");

        ApdexCalculator apdex = ObservabilityDiagKit.newApdexCalculator(300.0);
        for (AccessLogEntry entry : logs) {
            registry.incCounter("edge_http_requests_total",
                    Map.of("status", Integer.toString(entry.statusCode())), 1.0);
            if (entry.statusCode() >= 500) {
                apdex.recordFrustrated();
            } else {
                apdex.record(120.0);
            }
        }
        ApdexReport report = apdex.snapshot();
        registry.setGauge("edge_apdex_score", report.score());

        // 3. Record incident audit entry with exception fingerprint
        ExceptionFingerprint fp = ObservabilityDiagKit.fingerprintException(
                new IllegalStateException("Upstream 10.0.0.2 returned 500"));
        AuditTrailHashChain audit = ObservabilityDiagKit.newAuditChain();
        audit.append("sre-monitor", "INCIDENT_OPENED", "fp=" + fp.fingerprintHex() + ",apdex=" + report.score());

        assertEquals(0.50, report.score(), 1e-9);
        assertEquals(ApdexRating.POOR, report.rating());
        assertTrue(registry.export().contains("edge_apdex_score 0.5"));
        assertTrue(audit.verifyChain().valid());
    }
}
