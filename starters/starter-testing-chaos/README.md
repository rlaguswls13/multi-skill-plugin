# 🧪 starter-testing-chaos

> **Testing, Chaos & QA Engineering Starter Bundle (15 modules) — Batch 1 + Batch 2 + Batch 3**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose testing, fuzzing, synthetic data, snapshot verification, mock server, and chaos engineering modules behind the unified `TestingChaosKit` facade.

## Included Modules

### Batch 1 (Core Testing & Chaos)
- `skill-test-clock-time-travel-driver` — Thread-safe controllable `TimeTravelClock extends java.time.Clock` (`advanceBy`, `rewindBy`, `setInstant`, `tick`, `reset`)
- `skill-test-soft-assertion-collector` — Multi-failure `SoftAssertions` collector aggregating all failures into a single `MultipleAssertionError` on `assertAll()`
- `skill-test-pairwise-combinatorial` — Deterministic All-Pairs (2-Way) IPO combinatorial test case generator guaranteeing 100% pair coverage
- `skill-test-chaos-exception-monkey` — Seedable & scheduled `ChaosMonkey` fault/latency injector with `ChaosStats` telemetry
- `skill-test-port-ephemeral-allocator` — Collision-free local loopback TCP & UDP ephemeral port allocator and availability checker

### Batch 2 (Property-Based, Fuzzing, Synthetic Data & Golden Snapshots)
- `skill-test-property-based-shrinking` — Property-based testing runner (`PropertyTester`) with seedable `ints`/`strings`/`lists` generators and automatic minimal counterexample shrinking
- `skill-test-fuzz-byte-mutator` — Deterministic byte-level fuzzing mutator (`ByteFuzzMutator`) with bit-flips, insertions, deletions, boundary-byte splicing (`0x00`, `0xFF`, `0x7F`, `0x80`), and crossover
- `skill-test-kr-faker-realistic-data` — Seeded Korean realistic data generator (`KoreanFaker`) for Hangul full names, `010-XXXX-XXXX` phone numbers, 5-digit postal codes, Seoul/Busan/Gyeonggi road addresses, NTS-checksum-valid BRNs (`XXX-XX-XXXXX`), and company names
- `skill-test-deterministic-seeded-faker` — Deterministic global test data factory (`SeededFaker`) for RFC 4122 v4 UUIDs, emails, usernames, IPv4 addresses, dates, and weighted enum choices
- `skill-test-json-snapshot-verifier` — Golden-file JSON snapshot verifier (`JsonSnapshotVerifier`) with key-order-insensitive matching, dynamic ignored fields (`timestamp`, `requestId`), update-snapshot mode, and structured diff reports

### Batch 3 (HTTP VCR, Mock HTTP/SMTP/DNS Servers & Async Polling)
- `skill-test-contract-http-recorder` — HTTP request/response JSON cassette (VCR) recorder & deterministic replayer (`RECORD`, `REPLAY`, `AUTO`)
- `skill-test-mock-http-server-lite` — Declarative `com.sun.net.httpserver` loopback mock HTTP server with latency injection & request journal
- `skill-test-mock-smtp-inbox-sink` — Lightweight RFC 5321 loopback in-memory SMTP sink capturing emails for assertions
- `skill-test-mock-dns-resolver-stub` — In-memory DNS resolver stub (A/AAAA/CNAME/TXT/MX, wildcards, latency & fault injection)
- `skill-test-awaitility-polling-guard` — Fluent async polling & exponential-backoff assertion guard (`AwaitilityGuard`)

## Gradle Dependency
```groovy
dependencies {
    testImplementation 'com.msp:starter-testing-chaos:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    testImplementation 'com.github.rlaguswls13.multi-skill-plugin:starter-testing-chaos:2.0.0'
}
```

## Quick Start (`TestingChaosKit`)
```java
import com.msp.starter.testingchaos.TestingChaosKit;
import com.msp.test.chaosmonkey.ChaosMonkey;
import com.msp.test.clockdriver.TimeTravelClock;
import com.msp.test.pairwise.ParameterFactor;
import com.msp.test.pairwise.TestCase;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

// 1. Deterministic Time-Travel Clock
TimeTravelClock clock = TestingChaosKit.timeTravelClock(Instant.parse("2026-07-01T00:00:00Z"));
clock.advanceBy(Duration.ofMinutes(15));
clock.rewindBy(Duration.ofMinutes(5));

// 2. Soft Assertions (Collect all failures before failing)
TestingChaosKit.assertSoftly(softly -> {
    softly.assertEquals(200, response.status(), "HTTP status");
    softly.assertNotNull(response.body(), "body");
    softly.assertTrue(response.latencyMs() < 100, "latency budget");
});

// 3. Pairwise (2-Way) Combinatorial Test Matrix
List<TestCase> matrix = TestingChaosKit.pairwise(List.of(
        ParameterFactor.of("os", "Linux", "macOS", "Windows"),
        ParameterFactor.of("browser", "Chrome", "Firefox", "Safari"),
        ParameterFactor.of("auth", "JWT", "OAuth2")
));

// 4. Deterministic Chaos Monkey Fault Injection
ChaosMonkey monkey = TestingChaosKit.chaosMonkey()
        .seed(42L)
        .failureRate(0.25)
        .failOnCalls(1, 5)
        .fixedLatency(Duration.ofMillis(10))
        .build();
String payload = monkey.execute(() -> fetchUpstream());

// 5. Collision-Free Ephemeral Port Allocation
List<Integer> ports = TestingChaosKit.allocateTcpPorts(3);
boolean free = TestingChaosKit.isPortAvailable(ports.get(0));

// 6. Property-Based Testing with Automatic Shrinking (Batch 2)
var propResult = TestingChaosKit.propertyTester(42L, 200)
        .check(PropertyTester.ints(0, 10_000), n -> n < 42);
// propResult.minimalCounterexample() == 42

// 7. Seedable Byte-Level Fuzz Mutator (Batch 2)
var mutator = TestingChaosKit.byteFuzzMutator(2026L);
byte[] fuzzed = mutator.mutateHavoc(payloadBytes, 4);
byte[] spliced = mutator.spliceBoundary(payloadBytes);

// 8. Deterministic Korean Realistic Faker (Batch 2)
var kr = TestingChaosKit.koreanFaker(82L);
var person = kr.person(); // Hangul name, 010-XXXX-XXXX, Seoul/Busan/Gyeonggi address, valid BRN

// 9. Deterministic Global Seeded Faker (Batch 2)
var faker = TestingChaosKit.seededFaker(9001L);
var id = faker.uuid();
var email = faker.email("qa.dev");

// 10. Golden-File JSON Snapshot Verifier (Batch 2)
var verifier = TestingChaosKit.jsonSnapshotVerifier("timestamp", "requestId");
verifier.assertMatches(Path.of("src/test/resources/snapshots/order.json"), actualJson);
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
# Batch 1
.\gradlew.bat :modules:skill-test-clock-time-travel-driver:jar
.\gradlew.bat :modules:skill-test-soft-assertion-collector:jar
.\gradlew.bat :modules:skill-test-pairwise-combinatorial:jar
.\gradlew.bat :modules:skill-test-chaos-exception-monkey:jar
.\gradlew.bat :modules:skill-test-port-ephemeral-allocator:jar

# Batch 2
.\gradlew.bat :modules:skill-test-property-based-shrinking:jar
.\gradlew.bat :modules:skill-test-fuzz-byte-mutator:jar
.\gradlew.bat :modules:skill-test-kr-faker-realistic-data:jar
.\gradlew.bat :modules:skill-test-deterministic-seeded-faker:jar
.\gradlew.bat :modules:skill-test-json-snapshot-verifier:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.

---

## Batch 4 Expansion (20 Modules Total)

| # | Module | Key Class | Capability |
|---|---|---|---|
| 16 | `skill-test-concurrency-stress-runner` | `ConcurrencyStressRunner` | Barrier-synchronized multi-threaded concurrency stress runner |
| 17 | `skill-test-linearizability-checker` | `LinearizabilityChecker` | Wing-Gong concurrent history linearizability verifier |
| 18 | `skill-test-micro-benchmark-harness` | `MicroBenchmarkHarness` | Zero-dependency micro-benchmark harness with blackhole & percentiles |
| 19 | `skill-test-load-generator-open-loop` | `OpenLoopLoadGenerator` | Open-loop constant-rate load generator (no coordinated omission) |
| 20 | `skill-test-memory-allocation-asserter` | `MemoryAllocationAsserter` | Thread-level JVM heap allocation budget asserter |


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-test-chaos-network-proxy-lite` | `ChaosNetworkProxyLite` | 지연/연결절단 주입 루프백 TCP 카오스 프록시 |
| 22 | `skill-test-flaky-test-quarantine-log` | `FlakyTestQuarantineTracker` | 테스트 이력 기반 Flaky 판별 및 자동 격리 추적기 |
| 23 | `skill-test-mutation-operator-lite` | `MutationOperatorLite` | 연산자 변이(Mutation) 생성 및 킬 스코어 평가기 |
| 24 | `skill-test-boundary-value-generator` | `BoundaryValueGenerator` | 수치/문자열 길이 경계값 분석(BVA) 테스트 벡터 생성기 |
| 25 | `skill-test-state-machine-model-check` | `StateMachineModelChecker` | BFS 상태 공간 불변식 검증 및 데드락 모델 체커 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-test-idempotency-contract-probe`: 반복 호출 결과·상태 불변성 멱등성 계약 프로브 (`TestingChaosKit.verifyIdempotency()`)
- `skill-test-backward-compat-json-probe`: JSON Map 페이로드 하위 호환성(삭제/타입변경) 검증 프로브 (`TestingChaosKit.checkJsonBackwardCompat()`)
- `skill-test-table-driven-case-runner`: Go 스타일 테이블 주도 테스트 케이스 일괄 실행기 (`TestingChaosKit.runTableCases()`)
- `skill-test-deep-object-diff-asserter`: 재귀 JSONPath 스타일 중첩 객체/Map/List Diff 검증기 (`TestingChaosKit.deepDiff()`)
- `skill-test-sql-query-count-asserter`: DML 분류 및 N+1 회귀 탐지 SQL 쿼리 수 검증기 (`TestingChaosKit.newSqlQueryCountAsserter()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-test-log-capture-appender-spy`: `TestingChaosKit.attachLogSpy(name)` — JUL 로그 메시지·레벨 캡처 및 단언 스파이
- `skill-test-stdout-stderr-capturer`: `TestingChaosKit.captureStdStreams(action)` — `System.out`/`err` 안전 격리 캡처 유틸
- `skill-test-temp-file-tree-builder`: `TestingChaosKit.newTempFileTree()` — 선언적 DSL 임시 디렉터리·파일 트리 빌더
- `skill-test-fixture-yaml-json-loader`: `TestingChaosKit.interpolateFixture(...)` — 클래스패스 테스트 픽스처 로딩·변수 치환 로더
- `skill-test-golden-csv-comparator`: `TestingChaosKit.compareGoldenCsv(...)` — 컬럼 순서 무시·부동소수점 오차 허용 CSV 비교기

## Batch 8 Expansion (Modules #36–#40)
- `skill-test-shadow-traffic-comparator`: `TestingChaosKit.newShadowTrafficComparator(...)` — 비동기 섀도우 트래픽(Prod vs Candidate) 비교기 및 예외 격리 통계
- `skill-test-perf-regression-gate`: `TestingChaosKit.evaluatePerfRegressionP95(...)` — 기준 대비 P95 지연시간 성능 회귀 게이트
- `skill-test-thread-leak-detector-rule`: `TestingChaosKit.newThreadLeakDetector()` — 실행 전후 비데몬 스레드 누수 감지기
- `skill-test-resource-close-spy-guard`: `TestingChaosKit.newResourceCloseSpyGuard()` — `AutoCloseable` `close()` 누락 및 이중 해제 감시 스파이
- `skill-test-retry-rule-verifier`: `TestingChaosKit.failTimesThenReturn(n, val)` — 재시도 로직 검증용 N회 실패 후 성공 결정론적 스텁

## Batch 9 Expansion (Modules #41–#45)
- `skill-test-circuit-state-simulator`: `TestingChaosKit.newCircuitStateSimulator(...)` — 결정론적 서킷 브레이커 상태 전이 시나리오 시뮬레이터
- `skill-test-rate-limit-burst-prober`: `TestingChaosKit.probeRateLimitBurst(...)` — 레이트 리미터 버스트·지속 처리량 정확도 검증 프로버
- `skill-test-encoding-mojibake-prober`: `TestingChaosKit.probeEncodingMojibake(pipeline)` — 한글·이모지·다국어 UTF-8 깨짐(Mojibake) 회귀 코퍼스
- `skill-test-security-payload-corpus`: `TestingChaosKit.verifySecurityPayloadsBlocked(...)` — SQLi/XSS/PathTraversal/SSRF/CRLF 방어 회귀 페이로드 코퍼스
- `skill-test-regex-redos-benchmark`: `TestingChaosKit.probeRegexRedos(...)` — 스텝 예산 기반 결정론적 ReDoS 역추적 벤치마크 프로브

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-test-api-latency-cdf-plotter`: `TestingChaosKit.renderLatencyCdfAscii(samples, width)` — 지연시간 백분위 CDF 계산 및 ASCII 차트 렌더러
- `skill-test-mock-oauth-jwks-server`: `TestingChaosKit.startMockJwksServer(json)` — 루프백 `127.0.0.1:0` OAuth JWKS 목 HTTP 서버
- `skill-test-mock-webhook-receiver`: `TestingChaosKit.startMockWebhookReceiver()` — 루프백 `127.0.0.1:0` 웹훅 수신 캡처 목 서버
- `skill-test-test-impact-graph-lite`: `TestingChaosKit.newTestImpactGraph()` — 변경 모듈 기반 전이적 영향 테스트 분석 그래프
- `skill-test-chaos-disk-full-stream`: `TestingChaosKit.newChaosDiskFullStream(out, maxBytes)` — ENOSPC 디스크 풀 장애 주입 출력 스트림
