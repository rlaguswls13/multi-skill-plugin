# 📊 starter-observability-diag

> **Observability & Diagnostics Starter Bundle (15 Modules) — Batch 1 (Prometheus, Apdex, Audit Chain, Exception Fingerprinter, CLF Parser) + Batch 2 (StatsD/DogStatsD Codec, OTLP/JSON Span Serializer, Ring-Buffer Span Tracer, Tail-Based & Head-Based Trace Samplers) + Batch 3 (MDC Scoped Context Bridge, Structured JSON Log Encoder, Log Rate-Limit Deduplicator, Log PII Auto-Masker, Stacktrace Root-Cause Compactor)**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose observability, distributed tracing, structured logging & SRE diagnostics modules behind the unified `ObservabilityDiagKit` facade.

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

### Batch 3 (Structured Logging, Virtual-Thread MDC, PII Masking & Stacktrace Compaction)
- `skill-obs-mdc-scoped-context-bridge` — Immutable `MdcContext` with `ThreadLocal` + `AutoCloseable` `MdcScope`, plus `wrap(Runnable/Callable/Supplier/ExecutorService)` for seamless propagation across Java 21 Virtual Threads & `CompletableFuture`
- `skill-obs-structured-json-log-encoder` — Reusable `ThreadLocal<StringBuilder>` zero-alloc JSON log encoder supporting `ECS`, `GCP_CLOUD_LOGGING`, and `DATADOG` schemas with RFC 8259 escaping, MDC promotion, and exception formatting
- `skill-obs-log-rate-limit-deduplicator` — Tumbling-window log flood protection wrapper with configurable burst limit, LRU key cap, injectable clock, and suppressed-count summary emission
- `skill-obs-log-pii-auto-masker-layout` — Real-time sensitive PII auto-masker (Luhn-verified credit cards, Korean RRNs, JWTs, Bearer tokens, API keys, emails, Korean phone numbers, and custom regex rules)
- `skill-obs-stacktrace-root-cause-compact` — Root-cause-first stacktrace compactor that collapses noisy framework packages (`java.`, `sun.`, `org.springframework.`, `io.netty.`, etc.) into `[... N framework frames omitted]` with single-line and multi-line output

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

// 11. Virtual-Thread & Async MDC Scoped Context Bridge (Batch 3)
try (MdcScope scope = ObservabilityDiagKit.openMdcScope(Map.of("traceId", "t-123", "tenant", "acme"))) {
    ExecutorService vtPool = ObservabilityDiagKit.wrapExecutorWithMdc(Executors.newVirtualThreadPerTaskExecutor());
    vtPool.submit(() -> ObservabilityDiagKit.currentMdcContext().get("traceId")); // "t-123"
}

// 12. ECS / GCP / Datadog Zero-Alloc Structured JSON Log Encoder (Batch 3)
String ecsJson = ObservabilityDiagKit.encodeJsonLog(LogSchema.ECS, LogRecord.builder()
        .level(LogLevel.ERROR)
        .serviceName("checkout-api")
        .message("Downstream timeout")
        .mdc("traceId", "t-123")
        .build());

// 13. Log Flood Protection Rate-Limit Deduplicator (Batch 3)
LogRateLimitDeduplicator dedup = ObservabilityDiagKit.newLogRateLimitDeduplicator(60_000L, 3);
dedup.logIfAllowed("db.timeout", "DB pool exhausted", System.err::println);

// 14. Real-Time Log PII Auto-Masker (Batch 3)
String safeLog = ObservabilityDiagKit.maskLogPii(
        "card=4111-1111-1111-1111 rrn=900101-1234567 email=ops@acme.io phone=010-1234-5678");

// 15. Root-Cause-First Stacktrace Compactor (Batch 3)
String compactLine = ObservabilityDiagKit.formatCompactStackTraceSingleLine(exception);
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
.\gradlew.bat :modules:skill-obs-mdc-scoped-context-bridge:jar
.\gradlew.bat :modules:skill-obs-structured-json-log-encoder:jar
.\gradlew.bat :modules:skill-obs-log-rate-limit-deduplicator:jar
.\gradlew.bat :modules:skill-obs-log-pii-auto-masker-layout:jar
.\gradlew.bat :modules:skill-obs-stacktrace-root-cause-compact:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-obs-health-readiness-liveness` (`com.msp.obs.k8shealth`) — Kubernetes `/healthz` Liveness & `/readyz` Readiness probe registry
- `skill-obs-dependency-health-circuit` (`com.msp.obs.dephealth`) — Dependency health state machine (`HEALTHY`/`DEGRADED`/`UNHEALTHY`)
- `skill-obs-golden-signals-aggregator` (`com.msp.obs.goldensignals`) — SRE Four Golden Signals (Latency/Traffic/Errors/Saturation) aggregator
- `skill-obs-red-method-endpoint-tracker` (`com.msp.obs.redtracker`) — Per-endpoint RED (Rate, Errors, Duration) tracker
- `skill-obs-histogram-bucket-aggregator` (`com.msp.obs.histbucket`) — Prometheus cumulative histogram bucket aggregator & text formatter


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-obs-gauge-rate-counter-registry` | `MetricsRegistryLite` | Counter/Gauge 메트릭 레지스트리 및 Prometheus 텍스트 포맷터 |
| 22 | `skill-obs-alert-rule-threshold-engine` | `AlertRuleThresholdEngine` | 임계치 + 지속시간(`for`) 기반 알람 상태 평가 엔진 |
| 23 | `skill-obs-alert-flap-dampener` | `AlertFlapDampener` | 진동(Flapping) 알람 억제용 히스테리시스/쿨다운 댐프너 |
| 24 | `skill-obs-alert-dedup-grouping-router` | `AlertDedupGroupingRouter` | 라벨 핑거프린트 알람 중복 제거 및 그룹핑 라우터 |
| 25 | `skill-obs-incident-timeline-builder` | `IncidentTimelineBuilder` | 장애 타임라인 정렬·MTTD/MTTR 산출 및 Markdown 리포트 빌더 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-obs-flamegraph-folded-exporter`: Folded-Stack 플레임그래프 집계·내보내기 (`ObservabilityDiagKit.newFlamegraphExporter()`)
- `skill-obs-method-call-tree-profiler`: 스코프 기반 계층형 메서드 콜트리·Self-Time 프로파일러 (`ObservabilityDiagKit.newCallTreeProfiler()`)
- `skill-obs-allocation-rate-tracker`: 슬라이딩 윈도우 메모리 할당률(B/s, MB/s) 추적기 (`ObservabilityDiagKit.newAllocationRateTracker()`)
- `skill-obs-thread-pool-saturation-probe`: `ThreadPoolExecutor` 워커/큐 포화도 프로브 (`ObservabilityDiagKit.newThreadPoolSaturationProbe()`)
- `skill-obs-object-graph-size-estimator`: 순환 참조 안전 64-bit JVM 객체 그래프 크기 추정기 (`ObservabilityDiagKit.estimateObjectGraphSize()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-obs-weakref-leak-canary-lite`: `ObservabilityDiagKit.newLeakCanary(clock, grace)` — GC 회수 실패 객체 탐지 Leak Canary
- `skill-obs-config-drift-detector`: `ObservabilityDiagKit.detectConfigDrift(base, cur)` — 런타임 환경설정 변경(Drift) 감사 탐지기
- `skill-obs-canary-metric-comparator`: `ObservabilityDiagKit.compareCanaryMetrics(...)` — Baseline vs Canary Mann-Whitney/P95 판정기
- `skill-obs-sla-uptime-downtime-ledger`: `ObservabilityDiagKit.evaluateSlaLedger(...)` — 헬스 프로브 기반 가용률·다운타임·에러버짓 원장 계산기
- `skill-obs-synthetic-http-probe-runner`: `ObservabilityDiagKit.newSyntheticProbeRunner(transport)` — 다중 엔드포인트 상태·본문·지연시간 합성 모니터링 러너


## Batch 8 Expansion (Modules #36–#40)
- `skill-obs-correlation-id-generator`: `ObservabilityDiagKit.newCorrelationIdGenerator(prefix)` — 시간순 Correlation ID 생성·검증기
- `skill-obs-baggage-cost-attribution`: `ObservabilityDiagKit.newCostAttribution()` — 테넌트/기능별 호출 비용(CPU/유닛) 어트리뷰션 집계기
- `skill-obs-sql-query-tag-commenter`: `ObservabilityDiagKit.annotateSqlCommenter(sql, tags)` — SQLCommenter 표준 트레이스 주석 부착/파싱기
- `skill-obs-feature-usage-telemetry`: `ObservabilityDiagKit.newFeatureUsageTelemetry()` — 기능별 호출 빈도·고유 사용자 텔레메트리 수집기
- `skill-obs-error-budget-policy-gate`: `ObservabilityDiagKit.newErrorBudgetPolicyGate(...)` — SLO 에러 버젯 배포 동결(Freeze) 자동 판정 게이트

## Batch 9 Expansion (Modules #41–#45)
- `skill-obs-diagnostic-bundle-zipper`: `ObservabilityDiagKit.createDiagnosticZipBundle(...)` — 스레드 덤프·JVM 메트릭·마스킹 설정 ZIP 번들 생성기
- `skill-obs-heartbeat-deadman-switch`: `ObservabilityDiagKit.newDeadmanSwitch(clock)` — 배치/크론 미실행 감시 Dead-Man's Switch 워치독
- `skill-obs-queue-lag-consumer-monitor`: `ObservabilityDiagKit.newQueueLagMonitor()` — 프로듀서/컨슈머 오프셋 랙 및 해소 ETA 추정기
- `skill-obs-cache-hit-miss-analyzer`: `ObservabilityDiagKit.newCacheHitMissAnalyzer()` — 캐시 히트/미스/축출률 및 핫키 편중도 분석기
- `skill-obs-dns-latency-drift-monitor`: `ObservabilityDiagKit.newDnsDriftMonitor(resolver, clock)` — 도메인별 DNS 응답 지연·IP 변경 드리프트 감시기

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-obs-log-level-dynamic-switcher`: `ObservabilityDiagKit.newLogLevelSwitcher(rootLevel)` — 계층형 런타임 로그 레벨 동적 스위처
- `skill-obs-cert-expiration-watchlist`: `ObservabilityDiagKit.newCertExpirationWatchlist(clock, warnDays, critDays)` — TLS/X.509 인증서 만료 워치리스트
- `skill-obs-rate-limit-rejection-audit`: `ObservabilityDiagKit.newRateLimitRejectionAuditor()` — 테넌트/라우트별 Rate Limit 거절 감사 집계기
- `skill-obs-json-log-query-filter`: `ObservabilityDiagKit.filterJsonLogs(ndjson, field, value, msgContains)` — NDJSON 구조화 로그 필드/키워드 필터
- `skill-obs-metric-cardinality-guard`: `ObservabilityDiagKit.newMetricCardinalityGuard(maxSeries, maxLen)` — 메트릭 라벨 카디널리티 폭증 가드
