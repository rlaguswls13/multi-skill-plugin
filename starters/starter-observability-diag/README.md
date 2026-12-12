# 📊 starter-observability-diag

> **Observability & Diagnostics Starter Bundle (10 Modules) — Batch 1 (Prometheus, Apdex, Audit Chain, Exception Fingerprinter, CLF Parser) + Batch 2 (StatsD/DogStatsD Codec, OTLP/JSON Span Serializer, Ring-Buffer Span Tracer, Tail-Based & Head-Based Trace Samplers)**

Zero-dependency Java 21 domain starter aggregating 10 single-purpose observability, distributed tracing & SRE diagnostics modules behind the unified `ObservabilityDiagKit` facade.

## Included Modules
- `skill-obs-prometheus-text-exporter` — Prometheus Text Exposition Format (0.0.4) registry & exporter (`COUNTER`, `GAUGE`, `HISTOGRAM`) with `# HELP`, `# TYPE`, label escaping, and deterministic output ordering
- `skill-obs-apdex-satisfaction-calc` — Apdex (Application Performance Index) satisfaction score calculator (`(Satisfied + 0.5 * Tolerating) / Total`) with configurable threshold `T` and standard rating bands
- `skill-obs-audit-trail-hash-chain` — Tamper-evident SHA-256 hash-chained immutable audit log (`append`, `verifyChain`, exact tamper index detection)
- `skill-obs-exception-fingerprint-hasher` — Sentry-style exception grouping fingerprinter (root cause unwrapping, framework frame filtering, dynamic token normalization, SHA-256 hash)
- `skill-obs-http-access-log-clf-parser` — High-speed zero-backtrack Apache/Nginx Common Log Format (CLF) & Combined Log Format parser

### Batch 2 (Distributed Tracing, OTLP/JSON & StatsD/DogStatsD)
- `skill-obs-statsd-dogstatsd-formatter` — StatsD & DogStatsD wire-protocol formatter/parser (`c`, `g`, `ms`, `h`, `s`, `d`, `@sampleRate`, `#tags`)
- `skill-obs-otlp-span-json-serializer` — OpenTelemetry OTLP/JSON `resourceSpans` serializer with typed attributes, `parentSpanId`, nanosecond timestamps, and status codes
- `skill-obs-span-context-ring-tracer` — Thread-safe bounded ring-buffer span collector with parent-child hierarchy, FIFO eviction, trace lookup, and ASCII span tree rendering
- `skill-obs-tail-based-trace-sampler` — Trace-level tail-based sampler deciding `KEEP`/`DROP` by error status, latency threshold (`>= maxDurationMs`), or fallback probabilistic rate
- `skill-obs-head-based-trace-sampler` — Deterministic SHA-256 `traceId`-hash head-based sampler combined with a per-second rate-limit cap (`maxSamplesPerSecond`)

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-observability-diag:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-observability-diag:2.0.0'
}
```

## Quick Start (`ObservabilityDiagKit`)
```java
import com.msp.obs.apdex.ApdexReport;
import com.msp.obs.auditchain.AuditTrailHashChain;
import com.msp.obs.clfparser.AccessLogEntry;
import com.msp.obs.excfingerprint.ExceptionFingerprint;
import com.msp.obs.prometheus.PrometheusRegistry;
import com.msp.starter.obsdiag.ObservabilityDiagKit;

import java.util.Map;

// 1. Prometheus Text Exposition Format (0.0.4)
PrometheusRegistry registry = ObservabilityDiagKit.newPrometheusRegistry()
        .registerCounter("http_requests_total", "Total HTTP requests")
        .registerHistogram("http_duration_seconds", "Request latency", 0.1, 0.5, 1.0);
registry.incCounter("http_requests_total", Map.of("method", "GET", "status", "200"), 1.0);
registry.observeHistogram("http_duration_seconds", Map.of("endpoint", "/orders"), 0.25);
String metricsPayload = registry.export();

// 2. Apdex Satisfaction Calculator (T = 500ms)
ApdexReport apdex = ObservabilityDiagKit.calculateApdex(500.0, 120, 450, 900, 2500);
// score = 0.625, rating = ApdexRating.POOR

// 3. Tamper-Evident SHA-256 Audit Trail Hash Chain
AuditTrailHashChain audit = ObservabilityDiagKit.newAuditChain();
audit.append("sre-admin", "CONFIG_CHANGE", "rateLimit=1000");
boolean intact = audit.verifyChain().valid(); // true

// 4. Sentry-Style Exception Fingerprinting
ExceptionFingerprint fp = ObservabilityDiagKit.fingerprintException(
        new IllegalStateException("Order 550e8400-e29b-41d4-a716-446655440000 failed from 10.0.0.8"));
String issueGroupId = fp.fingerprintHex();

// 5. Apache/Nginx CLF & Combined Access Log Parser
AccessLogEntry entry = ObservabilityDiagKit.parseAccessLog(
        "127.0.0.1 - frank [10/Oct/2026:13:55:36 +0000] \"GET /api/v1/health HTTP/1.1\" 200 128 \"-\" \"curl/8.5.0\"");

// 6. StatsD & DogStatsD Packet Formatter / Parser (Batch 2)
String statsd = ObservabilityDiagKit.formatStatsd(
        StatsdMetric.distribution("checkout.latency", 84.5, 0.25, List.of("env:prod")));
// "checkout.latency:84.5|d|@0.25|#env:prod"

// 7. OpenTelemetry OTLP/JSON Span Serializer (Batch 2)
String otlpJson = ObservabilityDiagKit.serializeOtlpSpans("checkout-service", List.of(
        OtlpSpan.builder()
                .traceId("4bf92f3577b34da6a3ce929d0e0e4736")
                .spanId("00f067aa0ba902b7")
                .name("GET /orders")
                .startTimeUnixNano(1_700_000_000_000_000_000L)
                .endTimeUnixNano(1_700_000_000_050_000_000L)
                .status(OtlpStatus.ok())
                .build()));

// 8. In-Memory Ring-Buffer Span Tracer & ASCII Tree (Batch 2)
RingSpanTracer tracer = ObservabilityDiagKit.newRingSpanTracer(64);
tracer.record(TraceSpan.of("t1", "s1", null, "GET /checkout", 1000, 120, false));
tracer.record(TraceSpan.of("t1", "s2", "s1", "payment.charge", 1015, 90, false));
String tree = tracer.renderAsciiTree("t1");

// 9. Tail-Based Trace Sampler (Batch 2)
TailBasedTraceSampler tailSampler = ObservabilityDiagKit.newTailBasedTraceSampler(250, 0.05);
tailSampler.addSpan(new TailSpan("t1", "s1", "GET /checkout", 1000, 310, false));
TailSamplingResult tailResult = tailSampler.completeTrace("t1"); // KEEP (LATENCY_THRESHOLD_EXCEEDED)

// 10. Head-Based Trace Sampler with Per-Second Cap (Batch 2)
HeadBasedTraceSampler headSampler = ObservabilityDiagKit.newHeadBasedTraceSampler(0.20, 500);
boolean admitted = headSampler.shouldSample("4bf92f3577b34da6a3ce929d0e0e4736").isSampled();
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-obs-prometheus-text-exporter:jar
.\gradlew.bat :modules:skill-obs-apdex-satisfaction-calc:jar
.\gradlew.bat :modules:skill-obs-audit-trail-hash-chain:jar
.\gradlew.bat :modules:skill-obs-exception-fingerprint-hasher:jar
.\gradlew.bat :modules:skill-obs-http-access-log-clf-parser:jar
.\gradlew.bat :modules:skill-obs-statsd-dogstatsd-formatter:jar
.\gradlew.bat :modules:skill-obs-otlp-span-json-serializer:jar
.\gradlew.bat :modules:skill-obs-span-context-ring-tracer:jar
.\gradlew.bat :modules:skill-obs-tail-based-trace-sampler:jar
.\gradlew.bat :modules:skill-obs-head-based-trace-sampler:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
