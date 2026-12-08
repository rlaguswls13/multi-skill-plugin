# 📊 starter-observability-diag

> **Observability & Diagnostics Starter Bundle — Prometheus Text Exporter (0.0.4), Apdex Satisfaction Calculator, SHA-256 Audit Trail Hash Chain, Sentry-Style Exception Fingerprinter, and High-Speed CLF/Combined Access Log Parser**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose observability & SRE diagnostics modules behind the unified `ObservabilityDiagKit` facade.

## Included Modules
- `skill-obs-prometheus-text-exporter` — Prometheus Text Exposition Format (0.0.4) registry & exporter (`COUNTER`, `GAUGE`, `HISTOGRAM`) with `# HELP`, `# TYPE`, label escaping, and deterministic output ordering
- `skill-obs-apdex-satisfaction-calc` — Apdex (Application Performance Index) satisfaction score calculator (`(Satisfied + 0.5 * Tolerating) / Total`) with configurable threshold `T` and standard rating bands
- `skill-obs-audit-trail-hash-chain` — Tamper-evident SHA-256 hash-chained immutable audit log (`append`, `verifyChain`, exact tamper index detection)
- `skill-obs-exception-fingerprint-hasher` — Sentry-style exception grouping fingerprinter (root cause unwrapping, framework frame filtering, dynamic token normalization, SHA-256 hash)
- `skill-obs-http-access-log-clf-parser` — High-speed zero-backtrack Apache/Nginx Common Log Format (CLF) & Combined Log Format parser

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
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-obs-prometheus-text-exporter:jar
.\gradlew.bat :modules:skill-obs-apdex-satisfaction-calc:jar
.\gradlew.bat :modules:skill-obs-audit-trail-hash-chain:jar
.\gradlew.bat :modules:skill-obs-exception-fingerprint-hasher:jar
.\gradlew.bat :modules:skill-obs-http-access-log-clf-parser:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
