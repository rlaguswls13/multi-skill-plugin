# 📘 `multi-skill-plugin` 전체 사용법 가이드 (`v4.0.0`)

> **1,332개 단일 기술 모듈 (`modules/*`) + 28대 도메인 Starter 번들 (`starters/*`) = 총 1,360 Standalone JAR**
>
> 모든 모듈은 **외부 런타임 의존성 Zero (Pure Java 21 Standard Library)**로 동작하며, 필요한 단일 `.jar` 파일 하나 또는 도메인 통합 Starter 번들 하나만 프로젝트에 추가해 즉시 사용할 수 있습니다.

---

## 1. 설치 방법 (3가지)

### 1-1. JitPack 원격 Maven 저장소 (Gradle — 권장)
```groovy
repositories {
    mavenCentral()
    maven { url 'https://jitpack.io' }
}

dependencies {
    // 방법 1: 단일 기술 모듈만 가볍게 임포트
    implementation 'com.github.rlaguswls13.multi-skill-plugin:skill-fin-option-black-scholes-calc:v4.0.0'
    implementation 'com.github.rlaguswls13.multi-skill-plugin:skill-val-open-redirect-target-guard:v4.0.0'

    // 방법 2: 도메인 통합 Starter 번들 임포트 (G01~G20 각 50모듈 통합)
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-crypto-pki:v4.0.0'
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-observability-diag:v4.0.0'
}
```

### 1-2. GitHub Release Standalone JAR 드롭인 (빌드 도구 무관)
1. [Releases](https://github.com/rlaguswls13/multi-skill-plugin/releases/tag/v4.0.0)에서 **`multi-skill-plugin-v4.0.0-standalone-jars.zip`**을 다운로드합니다.
2. 압축 해제 후 `modules/` 또는 `starters/` 하위의 원하는 `*-4.0.0.jar` 파일을 프로젝트 `libs/`에 복사합니다.
3. Gradle 기준 `implementation files('libs/<artifact>-4.0.0.jar')`로 즉시 참조합니다.

### 1-3. 로컬 소스 빌드 및 `~/.m2` 배포
```bash
# 개별 모듈 빌드
./gradlew :modules:skill-fmt-sarif-report-builder:jar

# 로컬 Maven 저장소 배포 (타 로컬 프로젝트에서 com.msp:<artifact>:4.0.0 참조)
./gradlew :starters:starter-fintech-ledger:publishToMavenLocal
```

---

## 2. 20대 신규 도메인 Starter (`G01`~`G20`) 빠른 시작 예제

> 각 도메인 Starter의 전체 50모듈 API 명세는 아래 3절의 개별 `README.md` 링크에서 확인할 수 있습니다.

### G01 `starter-crypto-pki` — `CryptoPkiKit`
```java
import com.msp.starter.cryptopki.CryptoPkiKit;

// CSRF Double-Submit, PASETO v4 검증, FPE/HKDF/WebAuthn/Shamir 등 50모듈 통합
byte[] key = CryptoPkiKit.hkdfSha256(ikm, salt, info, 32);
```

### G02 `starter-http-protocol` — `HttpProtocolKit`
```java
import com.msp.starter.httpproto.HttpProtocolKit;

// RFC 9111 Cache-Control, Webhook 서명, Host/SSRF 가드 등 50모듈 통합
boolean safeHost = HttpProtocolKit.isAllowedHost("api.example.com", java.util.Set.of("*.example.com"));
```

### G03 `starter-network-geo` — `NetworkGeoKit`
```java
import com.msp.starter.netgeo.NetworkGeoKit;

// CIDR 대수, H3/S2/PlusCode/Maidenhead, KR TM 좌표, KD/R-Tree 등 50모듈 통합
String plusCode = NetworkGeoKit.encodePlusCode(37.5665, 126.9780, 10);
```

### G04 `starter-sql-query` — `SqlQueryKit`
```java
import com.msp.starter.sqlquery.SqlQueryKit;

// 방언 변환, 테넌트 격리, DDL Diff, CDC, ANSI MERGE INTO 등 50모듈 통합
// 전체 API 및 예제: starters/starter-sql-query/README.md
```

### G05 `starter-resilience-flow` — `ResilienceFlowKit`
```java
import com.msp.starter.resilienceflow.ResilienceFlowKit;

// AIMD/Gradient2/CoDel, Disruptor, Maglev/EWMA LB, Graceful Drain 등 50모듈 통합
// 전체 API 및 예제: starters/starter-resilience-flow/README.md
```

### G06 `starter-probabilistic-sketch` — `ProbabilisticSketchKit`
```java
import com.msp.starter.probsketch.ProbabilisticSketchKit;

// Xor/Ribbon, KLL/DDSketch/HDR, Welch t-Test, MAB, K-Means++, HNSW 등 50모듈 통합
// 전체 API 및 예제: starters/starter-probabilistic-sketch/README.md
```

### G07 `starter-text-search` — `TextSearchKit`
```java
import com.msp.starter.textsearch.TextSearchKit;

// 한글 자모/초성, Grok/Drain, PII 마스킹, BPE Tokenizer, LLM Budget, Patience Diff 등 50모듈 통합
// 전체 API 및 예제: starters/starter-text-search/README.md
```

### G08 `starter-binary-codec` — `BinaryCodecKit`
```java
import com.msp.starter.binarycodec.BinaryCodecKit;

// Protobuf/Avro/Thrift, QR/Barcode, ELF/PE Magic, FP16, BCD, EBCDIC 등 50모듈 통합
// 전체 API 및 예제: starters/starter-binary-codec/README.md
```

### G09 `starter-cron-scheduling` — `CronSchedulingKit`
```java
import com.msp.starter.cronsched.CronSchedulingKit;

// RRULE, Watermark, Tumbling/Session Window, Ramp-Up, Cron 압축, Overtime 등 50모듈 통합
// 전체 API 및 예제: starters/starter-cron-scheduling/README.md
```

### G10 `starter-system-io` — `SystemIoKit`
```java
import com.msp.starter.systemio.SystemIoKit;

// FD Limit Probe(JPMS 안전), Shutdown Hook, Pipe Tee, Digest Stream, UStar TAR 등 50모듈 통합
// 전체 API 및 예제: starters/starter-system-io/README.md
```

### G11 `starter-data-format-diff` — `DataFormatDiffKit`
```java
import com.msp.starter.dataformat.DataFormatDiffKit;

String sbom = DataFormatDiffKit.newCycloneDxSbomBuilder()
        .addLibrary("skill-core", "4.0.0", "pkg:maven/com.msp/skill-core@4.0.0")
        .toJson("my-service", "1.0.0");

String sarif = DataFormatDiffKit.newSarifReportBuilder()
        .addFinding("SEC-001", "error", "Hardcoded secret", "src/App.java", 42)
        .toJson("msp-audit", "4.0.0");
```

### G12 `starter-observability-diag` — `ObservabilityDiagKit`
```java
import com.msp.starter.obsdiag.ObservabilityDiagKit;
import com.msp.obs.loglevel.DynamicLogLevelSwitcher.Level;

var switcher = ObservabilityDiagKit.newLogLevelSwitcher(Level.INFO);
switcher.setLevel("com.example.http", Level.DEBUG);

var guard = ObservabilityDiagKit.newMetricCardinalityGuard(1_000, 64);
boolean allowed = guard.admit("http_requests_total", java.util.Map.of("route", "/orders")).allowed();
```

### G13 `starter-event-messaging` — `EventMessagingKit`
```java
import com.msp.starter.eventmsg.EventMessagingKit;

var wf = EventMessagingKit.parseWorkflowYaml("""
        name: deploy
        steps:
          - id: build
            action: gradle.build
            needs: []
          - id: notify
            action: slack.send
            needs: [build]
        """);
java.util.List<String> order = wf.executionOrder(); // ["build", "notify"]
```

### G14 `starter-cache-datastruct` — `CacheDataStructKit`
```java
import com.msp.starter.cacheds.CacheDataStructKit;

int[] docs = {10, 11, 13, 200, 10_000};
byte[] compressed = CacheDataStructKit.encodeDeltaVarintPostings(docs);
int[] restored = CacheDataStructKit.decodeDeltaVarintPostings(compressed);

var pathTrie = CacheDataStructKit.<String>newWildcardPathTrie()
        .register("/api/**", "fallback")
        .register("/api/v1/users", "users");
```

### G15 `starter-fintech-ledger` — `FintechLedgerKit`
```java
import com.msp.starter.fintech.FintechLedgerKit;

double bondP = FintechLedgerKit.bondPrice(1_000.0, 0.05, 0.05, 5, 2); // 1000.0
double callP = FintechLedgerKit.blackScholesCall(100.0, 100.0, 1.0, 0.05, 0.20); // ~10.4506
```

### G16 `starter-validation-policy` — `ValidationPolicyKit`
```java
import com.msp.starter.valpolicy.ValidationPolicyKit;

String safeCsv = ValidationPolicyKit.neutralizeCsvFormula("=CMD|' /C calc'!A0"); // "'=CMD|..."
boolean safeRedirect = ValidationPolicyKit.isSafeRedirectTarget("/dashboard", java.util.Set.of("app.example.com"));
String safeXpath = ValidationPolicyKit.quoteXPathLiteral("O'Brien"); // "\"O'Brien\""
```

### G17 `starter-graph-math` — `GraphMathKit`
```java
import com.msp.starter.graphmath.GraphMathKit;

long nCr = GraphMathKit.newModularCombinatorics(1_000, 1_000_000_007L).nCr(10, 5); // 252
var crt = GraphMathKit.solveCrt(new long[]{2, 3, 2}, new long[]{3, 5, 7}); // x ≡ 23 (mod 105)
double dtw = GraphMathKit.dtwDistance(new double[]{1, 2, 3}, new double[]{1, 1, 2, 3}); // 0.0
```

### G18 `starter-dsl-template` — `DslTemplateKit`
```java
import com.msp.starter.dsltpl.DslTemplateKit;

var coords = DslTemplateKit.parseMavenCoords("com.msp:skill-core:4.0.0:sources@zip");
var vars = DslTemplateKit.extractTemplateVariables("Hello {{user}}, env=${ENV:-prod}");
var guard = DslTemplateKit.checkSafeExpression("price * qty", java.util.Set.of("price", "qty"));
```

### G19 `starter-testing-chaos` — `TestingChaosKit`
```java
import com.msp.starter.testingchaos.TestingChaosKit;

String cdf = TestingChaosKit.renderLatencyCdfAscii(new double[]{5, 10, 25, 50, 120}, 20);
try (var jwks = TestingChaosKit.startMockJwksServer("{\"keys\":[{\"kid\":\"k1\"}]}");
     var webhook = TestingChaosKit.startMockWebhookReceiver()) {
    // Ephemeral loopback 127.0.0.1:0 — closed cleanly via try-with-resources
}
```

### G20 `starter-cloud-config` — `CloudConfigKit`
```java
import com.msp.starter.cloudconfig.CloudConfigKit;

var rotation = CloudConfigKit.newDualKeySecretRotation("key-v1");
rotation.rotate("key-v2");
boolean acceptsBoth = rotation.verify("key-v1") && rotation.verify("key-v2"); // true

String banner = CloudConfigKit.renderStartupBanner("orders-api", "4.0.0", "prod", "21");
```

---

## 3. 28대 도메인 Starter 상세 `README.md` 전체 인덱스

| 구분 | Starter | 개별 가이드 |
| :---: | :--- | :--- |
| Legacy | `starter-security-auth` | [starters/starter-security-auth/README.md](../starters/starter-security-auth/README.md) |
| Legacy | `starter-resilience-concurrency` | [starters/starter-resilience-concurrency/README.md](../starters/starter-resilience-concurrency/README.md) |
| Legacy | `starter-date-time` | [starters/starter-date-time/README.md](../starters/starter-date-time/README.md) |
| Legacy | `starter-observability` | [starters/starter-observability/README.md](../starters/starter-observability/README.md) |
| Legacy | `starter-http-network` | [starters/starter-http-network/README.md](../starters/starter-http-network/README.md) |
| Legacy | `starter-sql-data` | [starters/starter-sql-data/README.md](../starters/starter-sql-data/README.md) |
| Legacy | `starter-probabilistic-algo` | [starters/starter-probabilistic-algo/README.md](../starters/starter-probabilistic-algo/README.md) |
| Legacy | `starter-string-codec` | [starters/starter-string-codec/README.md](../starters/starter-string-codec/README.md) |
| G01 | `starter-crypto-pki` | [starters/starter-crypto-pki/README.md](../starters/starter-crypto-pki/README.md) |
| G02 | `starter-http-protocol` | [starters/starter-http-protocol/README.md](../starters/starter-http-protocol/README.md) |
| G03 | `starter-network-geo` | [starters/starter-network-geo/README.md](../starters/starter-network-geo/README.md) |
| G04 | `starter-sql-query` | [starters/starter-sql-query/README.md](../starters/starter-sql-query/README.md) |
| G05 | `starter-resilience-flow` | [starters/starter-resilience-flow/README.md](../starters/starter-resilience-flow/README.md) |
| G06 | `starter-probabilistic-sketch` | [starters/starter-probabilistic-sketch/README.md](../starters/starter-probabilistic-sketch/README.md) |
| G07 | `starter-text-search` | [starters/starter-text-search/README.md](../starters/starter-text-search/README.md) |
| G08 | `starter-binary-codec` | [starters/starter-binary-codec/README.md](../starters/starter-binary-codec/README.md) |
| G09 | `starter-cron-scheduling` | [starters/starter-cron-scheduling/README.md](../starters/starter-cron-scheduling/README.md) |
| G10 | `starter-system-io` | [starters/starter-system-io/README.md](../starters/starter-system-io/README.md) |
| G11 | `starter-data-format-diff` | [starters/starter-data-format-diff/README.md](../starters/starter-data-format-diff/README.md) |
| G12 | `starter-observability-diag` | [starters/starter-observability-diag/README.md](../starters/starter-observability-diag/README.md) |
| G13 | `starter-event-messaging` | [starters/starter-event-messaging/README.md](../starters/starter-event-messaging/README.md) |
| G14 | `starter-cache-datastruct` | [starters/starter-cache-datastruct/README.md](../starters/starter-cache-datastruct/README.md) |
| G15 | `starter-fintech-ledger` | [starters/starter-fintech-ledger/README.md](../starters/starter-fintech-ledger/README.md) |
| G16 | `starter-validation-policy` | [starters/starter-validation-policy/README.md](../starters/starter-validation-policy/README.md) |
| G17 | `starter-graph-math` | [starters/starter-graph-math/README.md](../starters/starter-graph-math/README.md) |
| G18 | `starter-dsl-template` | [starters/starter-dsl-template/README.md](../starters/starter-dsl-template/README.md) |
| G19 | `starter-testing-chaos` | [starters/starter-testing-chaos/README.md](../starters/starter-testing-chaos/README.md) |
| G20 | `starter-cloud-config` | [starters/starter-cloud-config/README.md](../starters/starter-cloud-config/README.md) |

---

## 4. 품질 · 보안 · 트러블슈팅 노트

- **Zero 3rd-Party Runtime Dependency**: 모든 `modules/*` 및 `starters/*`의 런타임 클래스패스에는 외부 라이브러리가 없습니다.
- **XXE 방어 기본 적용**: `JunitXmlReportParser`, `LcovJacocoCoverageParser`, `PomXmlDependencyReader` 등 모든 XML 파서는 `disallow-doctype-decl=true`, 외부 엔티티 비활성화가 기본 적용되어 있습니다.
- **JPMS / 크로스 플랫폼 안전**: Linux JDK 21 모듈 시스템의 `InaccessibleObjectException`을 유발하는 비공개 JDK 리플렉션을 사용하지 않습니다(`com.sun.management.UnixOperatingSystemMXBean` 등 공개 API 사용).
- **버전 일치 확인**: `v4.0.0` 이후 모든 아티팩트 파일명은 `*-4.0.0.jar`입니다. 로컬에 구버전(`*-1.0.0.jar`, `*-2.0.0.jar`) 캐시가 남아 있다면 `./gradlew clean jar`로 정리하세요.
- **전체 1,332개 모듈 목록 확인**: 저장소 루트에서 `ls modules/` 또는 GitHub Releases의 `multi-skill-plugin-v4.0.0-standalone-jars.zip` 내부 `modules/` 폴더를 참고하세요.
