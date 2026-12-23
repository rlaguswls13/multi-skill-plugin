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
import com.msp.obs.headsampler.HeadBasedTraceSampler;
import com.msp.obs.headsampler.HeadSamplingDecision;
import com.msp.obs.jsonlog.LogLevel;
import com.msp.obs.jsonlog.LogRecord;
import com.msp.obs.jsonlog.LogSchema;
import com.msp.obs.jsonlog.StructuredJsonLogEncoder;
import com.msp.obs.logdedup.LogEmitDecision;
import com.msp.obs.logdedup.LogRateLimitConfig;
import com.msp.obs.logdedup.LogRateLimitDeduplicator;
import com.msp.obs.mdcbridge.MdcScope;
import com.msp.obs.otlp.OtlpSpan;
import com.msp.obs.otlp.OtlpSpanKind;
import com.msp.obs.otlp.OtlpStatus;
import com.msp.obs.piimasker.LogPiiAutoMasker;
import com.msp.obs.prometheus.PrometheusRegistry;
import com.msp.obs.ringtracer.RingSpanTracer;
import com.msp.obs.ringtracer.TraceSpan;
import com.msp.obs.stackcompact.CompactedStackTrace;
import com.msp.obs.statsd.StatsdMetric;
import com.msp.obs.statsd.StatsdMetricType;
import com.msp.obs.tailsampler.SamplingDecision;
import com.msp.obs.tailsampler.SamplingReason;
import com.msp.obs.tailsampler.TailBasedTraceSampler;
import com.msp.obs.tailsampler.TailSamplingConfig;
import com.msp.obs.tailsampler.TailSamplingResult;
import com.msp.obs.tailsampler.TailSpan;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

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

    @Test
    void shouldFormatAndParseStatsdAndDogStatsdPacketsViaKit() {
        StatsdMetric metric = StatsdMetric.distribution(
                "orders.latency.ms", 84.5, 0.25, List.of("env:prod", "tier:gold"));
        String packet = ObservabilityDiagKit.formatStatsd(metric);
        assertEquals("orders.latency.ms:84.5|d|@0.25|#env:prod,tier:gold", packet);

        StatsdMetric parsed = ObservabilityDiagKit.parseStatsd(packet);
        assertEquals(StatsdMetricType.DISTRIBUTION, parsed.type());
        assertEquals(metric, parsed);
        assertTrue(ObservabilityDiagKit.tryParseStatsd("broken").isEmpty());
    }

    @Test
    void shouldSerializeOtlpResourceSpansJsonViaKit() {
        OtlpSpan span = OtlpSpan.builder()
                .traceId("4bf92f3577b34da6a3ce929d0e0e4736")
                .spanId("00f067aa0ba902b7")
                .name("POST /payments")
                .kind(OtlpSpanKind.SERVER)
                .startTimeUnixNano(1_700_000_000_000_000_000L)
                .endTimeUnixNano(1_700_000_000_120_000_000L)
                .attribute("http.status_code", 201L)
                .status(OtlpStatus.ok())
                .build();

        String json = ObservabilityDiagKit.serializeOtlpSpans("payment-service", List.of(span));
        assertTrue(json.contains("\"resourceSpans\""));
        assertTrue(json.contains("\"service.name\",\"value\":{\"stringValue\":\"payment-service\"}"));
        assertTrue(json.contains("\"traceId\":\"4bf92f3577b34da6a3ce929d0e0e4736\""));
        assertTrue(json.contains("\"status\":{\"code\":1}"));
    }

    @Test
    void shouldCollectSpansInRingTracerAndRenderAsciiTreeViaKit() {
        RingSpanTracer tracer = ObservabilityDiagKit.newRingSpanTracer(8);
        tracer.record(TraceSpan.of("t100", "root", null, "GET /orders", 1000, 90, false));
        tracer.record(TraceSpan.of("t100", "child", "root", "inventory.check", 1010, 35, false));

        String tree = tracer.renderAsciiTree("t100");
        assertTrue(tree.contains("GET /orders [90ms] (span=root)"));
        assertTrue(tree.contains("└── inventory.check [35ms] (span=child)"));
        assertEquals(2, tracer.findByTraceId("t100").size());
    }

    @Test
    void shouldEvaluateTailBasedTraceSamplingPoliciesViaKit() {
        TailBasedTraceSampler sampler = ObservabilityDiagKit.newTailBasedTraceSampler(200, 0.0);
        sampler.addSpan(new TailSpan("t-err", "s1", "api", 0, 40, false));
        sampler.addSpan(new TailSpan("t-err", "s2", "db", 10, 20, true));

        TailSamplingResult errResult = sampler.completeTrace("t-err");
        assertEquals(SamplingDecision.KEEP, errResult.decision());
        assertEquals(SamplingReason.ERROR_DETECTED, errResult.reason());

        sampler.addSpan(new TailSpan("t-fast", "s3", "health", 0, 5, false));
        TailSamplingResult fastResult = sampler.completeTrace("t-fast");
        assertEquals(SamplingDecision.DROP, fastResult.decision());
    }

    @Test
    void shouldEvaluateDeterministicHeadBasedSamplingWithRateLimitViaKit() {
        AtomicLong sec = new AtomicLong(1_700_000_000L);
        Clock fixedClock = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return Instant.ofEpochSecond(sec.get()); }
        };

        HeadBasedTraceSampler sampler = ObservabilityDiagKit.newHeadBasedTraceSampler(1.0, 1, fixedClock);
        assertEquals(HeadSamplingDecision.SAMPLED, sampler.shouldSample("trace-a").decision());
        assertEquals(HeadSamplingDecision.DROPPED_BY_RATE_LIMIT, sampler.shouldSample("trace-b").decision());

        sec.incrementAndGet();
        assertEquals(HeadSamplingDecision.SAMPLED, sampler.shouldSample("trace-c").decision());
    }

    @Test
    void shouldRunEndToEndDistributedTracingAndExportPipeline() {
        String traceId = "abcdef0123456789abcdef0123456789";
        AtomicLong sec = new AtomicLong(1_700_000_010L);
        Clock clock = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return Instant.ofEpochSecond(sec.get()); }
        };

        // 1. Head-based admission
        HeadBasedTraceSampler head = ObservabilityDiagKit.newHeadBasedTraceSampler(1.0, 100, clock);
        assertTrue(head.shouldSample(traceId).isSampled());

        // 2. Collect in ring tracer & tail sampler
        RingSpanTracer ring = ObservabilityDiagKit.newRingSpanTracer(16);
        TailBasedTraceSampler tail = ObservabilityDiagKit.newTailBasedTraceSampler(
                TailSamplingConfig.of(100, 0.0), () -> 0.99);

        ring.record(TraceSpan.of(traceId, "1111111111111111", null, "edge.gateway", 1000, 140, false));
        ring.record(TraceSpan.of(traceId, "2222222222222222", "1111111111111111", "search.rpc", 1010, 120, false));

        for (TraceSpan s : ring.findByTraceId(traceId)) {
            tail.addSpan(new TailSpan(s.traceId(), s.spanId(), s.name(), s.startEpochMillis(), s.durationMillis(), s.error()));
        }

        // 3. Tail decision keeps slow trace -> serialize to OTLP/JSON & emit StatsD counter
        TailSamplingResult decision = tail.completeTrace(traceId);
        assertTrue(decision.isKept());
        assertEquals(SamplingReason.LATENCY_THRESHOLD_EXCEEDED, decision.reason());

        List<OtlpSpan> otlpSpans = ring.findByTraceId(traceId).stream()
                .map(s -> OtlpSpan.builder()
                        .traceId(s.traceId())
                        .spanId(s.spanId())
                        .parentSpanId(s.parentSpanId())
                        .name(s.name())
                        .startTimeUnixNano(s.startEpochMillis() * 1_000_000L)
                        .endTimeUnixNano((s.startEpochMillis() + s.durationMillis()) * 1_000_000L)
                        .build())
                .toList();

        String otlpJson = ObservabilityDiagKit.serializeOtlpSpans("search-gateway", otlpSpans);
        String statsdPacket = ObservabilityDiagKit.formatStatsd(
                StatsdMetric.counter("traces.exported", 1L, List.of("reason:latency")));

        assertTrue(otlpJson.contains("\"parentSpanId\":\"1111111111111111\""));
        assertEquals("traces.exported:1|c|#reason:latency", statsdPacket);
    }

    @Test
    void shouldPropagateMdcContextAcrossVirtualThreadsViaKit() throws Exception {
        ExecutorService vtExec = ObservabilityDiagKit.wrapExecutorWithMdc(Executors.newVirtualThreadPerTaskExecutor());
        try {
            Map<String, String> ctx = new LinkedHashMap<>();
            ctx.put("traceId", "vt-trace-123");
            ctx.put("tenant", "kr-prod");
            try (MdcScope ignored = ObservabilityDiagKit.openMdcScope(ctx)) {
                CompletableFuture<String> future = CompletableFuture.supplyAsync(
                        ObservabilityDiagKit.wrapSupplierWithMdc(() ->
                                ObservabilityDiagKit.currentMdcContext().get("traceId") + ":"
                                        + ObservabilityDiagKit.currentMdcContext().get("tenant")),
                        vtExec);
                assertEquals("vt-trace-123:kr-prod", future.get(5, TimeUnit.SECONDS));
            }
            assertTrue(ObservabilityDiagKit.currentMdcContext().isEmpty());
        } finally {
            vtExec.shutdown();
            assertTrue(vtExec.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void shouldEncodeStructuredJsonLogsAcrossSchemasViaKit() {
        LogRecord record = LogRecord.builder()
                .timestamp(Instant.parse("2026-12-13T12:00:00Z"))
                .level(LogLevel.WARN)
                .serviceName("checkout-api")
                .message("Slow downstream")
                .mdc("traceId", "abc123")
                .build();

        String ecs = ObservabilityDiagKit.encodeJsonLog(LogSchema.ECS, record);
        String gcp = ObservabilityDiagKit.encodeJsonLog(LogSchema.GCP_CLOUD_LOGGING, record);
        String dd = ObservabilityDiagKit.encodeJsonLog(LogSchema.DATADOG, record);

        assertTrue(ecs.contains("\"log.level\":\"WARN\""));
        assertTrue(gcp.contains("\"severity\":\"WARNING\""));
        assertTrue(dd.contains("\"dd.trace_id\":\"abc123\""));
    }

    @Test
    void shouldRateLimitAndSummarizeDuplicateLogsViaKit() {
        AtomicLong now = new AtomicLong(10_000L);
        LogRateLimitDeduplicator dedup = ObservabilityDiagKit.newLogRateLimitDeduplicator(
                LogRateLimitConfig.of(5_000L, 1), now::get);

        assertTrue(dedup.evaluate("kafka.lag").shouldEmit());
        assertFalse(dedup.evaluate("kafka.lag").shouldEmit());
        assertFalse(dedup.evaluate("kafka.lag").shouldEmit());

        now.addAndGet(5_000L);
        LogEmitDecision resumed = dedup.evaluate("kafka.lag");
        assertTrue(resumed.shouldEmit());
        assertEquals(2L, resumed.suppressedCountFromPreviousWindow());
    }

    @Test
    void shouldMaskSensitivePiiInLogsViaKit() {
        String raw = "card=4111-1111-1111-1111 rrn=900101-1234567 email=ops@acme.io phone=010-1234-5678";
        String masked = ObservabilityDiagKit.maskLogPii(raw);
        assertEquals("card=****-****-****-1111 rrn=900101-******* email=op***@acme.io phone=010-****-5678", masked);
    }

    @Test
    void shouldCompactRootCauseStacktraceAndRunEndToEndLoggingPipeline() throws Exception {
        IllegalStateException root = new IllegalStateException("Card 4111-1111-1111-1111 declined for ops@acme.io");
        root.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.acme.pay.CardGateway", "charge", "CardGateway.java", 77),
                new StackTraceElement("org.springframework.web.client.RestTemplate", "exchange", "RestTemplate.java", 610),
                new StackTraceElement("io.netty.channel.DefaultChannelPipeline", "fireRead", "DefaultChannelPipeline.java", 900)
        });
        RuntimeException outer = new RuntimeException("Checkout failed", root);
        outer.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.acme.web.CheckoutController", "submit", "CheckoutController.java", 31)
        });

        CompactedStackTrace compacted = ObservabilityDiagKit.compactStackTrace(outer);
        assertEquals("java.lang.IllegalStateException", compacted.rootCause().exceptionClass());
        assertEquals(2, compacted.totalFrameworkFramesOmitted());

        LogPiiAutoMasker masker = ObservabilityDiagKit.newLogPiiAutoMasker();
        StructuredJsonLogEncoder encoder = ObservabilityDiagKit.newJsonLogEncoder(LogSchema.ECS);
        AtomicLong clock = new AtomicLong(1_000L);
        LogRateLimitDeduplicator dedup = ObservabilityDiagKit.newLogRateLimitDeduplicator(
                LogRateLimitConfig.of(60_000L, 1), clock::get);

        List<String> sink = new ArrayList<>();
        try (MdcScope ignored = ObservabilityDiagKit.openMdcScope("traceId", "trace-e2e-99")) {
            String safeCompact = masker.mask(compacted.toSingleLine());
            dedup.logIfAllowed("checkout.decline", safeCompact, msg -> {
                LogRecord rec = LogRecord.builder()
                        .timestamp(Instant.parse("2026-12-13T12:30:00Z"))
                        .level(LogLevel.ERROR)
                        .serviceName("checkout")
                        .message(msg)
                        .mdc(ObservabilityDiagKit.currentMdcContext().asMap())
                        .build();
                sink.add(encoder.encode(rec));
            });
            // Duplicate within window suppressed
            dedup.logIfAllowed("checkout.decline", safeCompact, sink::add);
        }

        assertEquals(1, sink.size());
        assertTrue(sink.get(0).contains("\"trace.id\":\"trace-e2e-99\""));
        assertTrue(sink.get(0).contains("****-****-****-1111"));
        assertTrue(sink.get(0).contains("op***@acme.io"));
        assertFalse(sink.get(0).contains("4111-1111-1111-1111"));
        assertTrue(sink.get(0).contains("[omitted=2]"));
    }

    @Test
    void batch4ObservabilitySkillsThroughFacade() {
        var probes = ObservabilityDiagKit.newHealthProbeRegistry()
                .registerLiveness("jvm", com.msp.obs.k8shealth.ReadinessLivenessRegistry.CheckResult::up);
        assertEquals(200, probes.checkLiveness().httpStatusCode());

        var dep = ObservabilityDiagKit.newDependencyHealthCircuit("db", 1, 2, 1);
        dep.recordFailure();
        assertEquals(com.msp.obs.dephealth.DependencyHealthCircuit.DependencyState.DEGRADED, dep.snapshot().state());

        var gs = ObservabilityDiagKit.newGoldenSignalsAggregator(20);
        gs.recordRequest(15.0, false);
        assertEquals(15.0, gs.snapshot().p50Millis(), 1e-9);

        var red = ObservabilityDiagKit.newRedEndpointTracker();
        red.record("GET /v4", 12.0, 200);
        assertEquals(1L, red.stats("GET /v4").requestCount());

        var hist = ObservabilityDiagKit.newPrometheusHistogram("req_ms", 10.0, 50.0);
        hist.observe(20.0);
        assertTrue(hist.toPrometheusText().contains("req_ms_count 1"));
    }

    @Test
    void batch5ObservabilitySkillsThroughFacade() {
        var reg = ObservabilityDiagKit.newMetricsRegistry();
        reg.incrementCounter("jobs_total");
        assertEquals(1L, reg.counterValue("jobs_total"));

        var engine = ObservabilityDiagKit.newAlertRuleEngine();
        var rule = new com.msp.obs.alertrule.AlertRuleThresholdEngine.AlertRule(
                "r1", com.msp.obs.alertrule.AlertRuleThresholdEngine.Op.GT, 5.0, java.time.Duration.ZERO);
        assertEquals(com.msp.obs.alertrule.AlertRuleThresholdEngine.AlertState.FIRING,
                engine.evaluate(rule, 10.0, Instant.now()));

        var damp = ObservabilityDiagKit.newAlertFlapDampener(2, java.time.Duration.ofMinutes(1), java.time.Duration.ofMinutes(1));
        assertFalse(damp.shouldSuppress(true, Instant.parse("2026-12-15T00:00:00Z")));

        var router = ObservabilityDiagKit.newAlertRouter(List.of("svc"));
        var ev = new com.msp.obs.alertrouter.AlertDedupGroupingRouter.AlertEvent("A", "crit", Map.of("svc", "api"), "");
        assertEquals(1, router.deduplicateAndGroup(List.of(ev, ev)).get("svc=api").size());

        var tl = ObservabilityDiagKit.newIncidentTimeline("INC-9")
                .add(Instant.parse("2026-12-15T00:00:00Z"), com.msp.obs.timeline.IncidentTimelineBuilder.Phase.STARTED, "sys", "down")
                .build();
        assertTrue(tl.toMarkdown().contains("INC-9"));
    }

    @Test
    void batch6ObservabilitySkillsThroughFacade() {
        var fg = ObservabilityDiagKit.newFlamegraphExporter();
        fg.recordStack(List.of("main", "work"), 2);
        assertTrue(fg.exportFoldedText().contains("main;work 2"));

        var prof = ObservabilityDiagKit.newCallTreeProfiler();
        try (var ignored = prof.enter("op")) {}
        assertEquals(1, prof.roots().size());

        var alloc = ObservabilityDiagKit.newAllocationRateTracker(java.time.Duration.ofSeconds(1));
        alloc.recordAllocatedBytes(1024);
        assertEquals(1024L, alloc.snapshot().bytesInWindow());

        var sat = ObservabilityDiagKit.newThreadPoolSaturationProbe().evaluate(1, 10, 0, 10);
        assertEquals(com.msp.obs.poolprobe.ThreadPoolSaturationProbe.SaturationLevel.HEALTHY, sat.level());

        assertTrue(ObservabilityDiagKit.estimateObjectGraphSize(List.of("a", "b")).estimatedBytes() > 0);
    }

    @Test
    void batch7ObservabilitySkillsThroughFacade() {
        var canary = ObservabilityDiagKit.newLeakCanary(java.time.Clock.systemUTC(), java.time.Duration.ZERO);
        Object pinned = new Object();
        canary.watch(pinned, "pin");
        assertEquals(1, canary.retainedSuspects().size());

        assertTrue(ObservabilityDiagKit.detectConfigDrift(Map.of("a", "1"), Map.of("a", "2")).hasDrift());

        var cmp = ObservabilityDiagKit.compareCanaryMetrics(
                new double[]{10, 11, 12, 13}, new double[]{10, 11, 12, 13}, 1.2, 1.96);
        assertEquals(com.msp.obs.canary.CanaryMetricComparator.Verdict.PROMOTE, cmp.verdict());

        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        var sla = ObservabilityDiagKit.evaluateSlaLedger(
                List.of(new com.msp.obs.slaledger.SlaUptimeDowntimeLedger.ProbeEvent(t0, true)),
                t0.plusSeconds(60), 99.9);
        assertTrue(sla.slaMet());

        var probe = ObservabilityDiagKit.newSyntheticProbeRunner(spec ->
                new com.msp.obs.synthprobe.SyntheticHttpProbeRunner.TransportResponse(200, "OK", java.time.Duration.ofMillis(10)));
        assertTrue(probe.runOne(new com.msp.obs.synthprobe.SyntheticHttpProbeRunner.ProbeSpec(
                "h", "https://x", 200, "OK", java.time.Duration.ofMillis(100))).healthy());
    }

    @Test
    void batch8ObservabilitySkillsThroughFacade() {
        var cid = ObservabilityDiagKit.newCorrelationIdGenerator("req").generate();
        assertTrue(cid.startsWith("req-"));

        var cost = ObservabilityDiagKit.newCostAttribution();
        cost.record("t1", "search", 500, 1.5);
        assertEquals(1.5, cost.totalCostForTenant("t1"), 1e-9);

        assertTrue(ObservabilityDiagKit.annotateSqlCommenter("SELECT 1", Map.of("service", "api")).contains("service='api'"));

        var tel = ObservabilityDiagKit.newFeatureUsageTelemetry();
        tel.recordUsage("pdf", "u1");
        assertEquals(1L, tel.statsOf("pdf").uniqueUsers());

        var gate = ObservabilityDiagKit.newErrorBudgetPolicyGate(0.999, 0.2, 0.05, 14.4);
        assertEquals(com.msp.obs.budgetgate.ErrorBudgetPolicyGate.Decision.ALLOW,
                gate.evaluate(10_000, 1, 0.5).decision());
    }

    @Test
    void batch9ObservabilitySkillsThroughFacade() {
        byte[] zip = ObservabilityDiagKit.createDiagnosticZipBundle(Map.of("app.key", "secret"), Map.of());
        assertTrue(com.msp.obs.diagzip.DiagnosticBundleZipper.listEntries(zip).contains("threads.txt"));

        var sw = ObservabilityDiagKit.newDeadmanSwitch(java.time.Clock.systemUTC());
        sw.register("job1", java.time.Duration.ofMinutes(5));
        assertTrue(sw.overdueJobs().isEmpty());

        var lag = ObservabilityDiagKit.newQueueLagMonitor();
        lag.updateOffsets(0, 100, 80);
        assertEquals(20L, lag.totalLag());

        var cache = ObservabilityDiagKit.newCacheHitMissAnalyzer();
        cache.recordHit("k");
        assertEquals(1.0, cache.hitRatio(), 1e-6);

        var dns = ObservabilityDiagKit.newDnsDriftMonitor(h -> java.util.Set.of("1.2.3.4"), () -> 100L);
        assertFalse(dns.probe("api.test").drifted());
    }

    @Test
    void batch10ObservabilitySkillsThroughFacade() {
        var sw = ObservabilityDiagKit.newLogLevelSwitcher(com.msp.obs.loglevel.DynamicLogLevelSwitcher.Level.INFO);
        sw.setLevel("com.msp", com.msp.obs.loglevel.DynamicLogLevelSwitcher.Level.DEBUG);
        assertTrue(sw.isEnabled("com.msp.app", com.msp.obs.loglevel.DynamicLogLevelSwitcher.Level.DEBUG));

        var wl = ObservabilityDiagKit.newCertExpirationWatchlist(java.time.Clock.systemUTC(), 30, 7);
        wl.register("a", Instant.now().plusSeconds(86_400));
        assertEquals(1, wl.alertsOnly().size());

        var aud = ObservabilityDiagKit.newRateLimitRejectionAuditor();
        aud.record("t1", "/x", "BURST");
        assertEquals(1L, aud.totalRejections());

        var filtered = ObservabilityDiagKit.filterJsonLogs(
                "{\"level\":\"ERROR\",\"message\":\"boom\"}\n", "level", "ERROR", "boom");
        assertEquals(1, filtered.size());

        var cg = ObservabilityDiagKit.newMetricCardinalityGuard(1, 32);
        assertTrue(cg.admit("m", Map.of("k", "v1")).allowed());
        assertFalse(cg.admit("m", Map.of("k", "v2")).allowed());
    }
}
