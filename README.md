# 🧩 multi-skill-plugin (`v4.0.0`)

[![CI](https://github.com/rlaguswls13/multi-skill-plugin/actions/workflows/ci.yml/badge.svg)](https://github.com/rlaguswls13/multi-skill-plugin/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/rlaguswls13/multi-skill-plugin)](https://github.com/rlaguswls13/multi-skill-plugin/releases)
[![Java 21](https://img.shields.io/badge/Java-21-orange.svg)](https://adoptium.net/)
[![Dependencies](https://img.shields.io/badge/3rd--Party%20Dependencies-0%20(Zero)-brightgreen.svg)](#1-프로젝트-목표-및-아키텍처)

> **단일 기술(Single-Purpose Skill)을 독립 모듈(`modules/*`) 및 개별 `.jar` 형태로 제공하여, 다른 Java 프로그램에서 복잡한 프레임워크 의존성 없이 즉시 가져다 쓸 수 있는 순수 Java 21 경량 백엔드 기능 모음집**
>
> 🏆 **1,000-Skill 확장 마스터 로드맵 100% 완주 (`v4.0.0`)**

- **누적 모듈**: **1,332개 단일 기술 모듈 (`modules/*`)** + **28대 도메인 Starter 번들 (`starters/*`)** = **총 1,360개 Standalone JAR**
- **런타임 외부 의존성**: **Zero (0개)** — 순수 Java 21 표준 라이브러리(`java.*`, `javax.*`, `com.sun.*`)만 사용 (`JUnit 5`는 `testImplementation` 전용)
- **품질 검증**: Windows + Linux (`ubuntu-latest`, JDK 21 Temurin) GitHub Actions CI **4연속 GREEN**, **`6,978` `@Test` 메서드**, `FqcnCollisions=0`, `MissingTests=0`, `LowTests(<3)=0`, deprecation 경고 **0건**
- **사용 가이드 허브**: [📘 전체 사용법 가이드 (`docs/USAGE_GUIDE.md`)](docs/USAGE_GUIDE.md) · [📋 변경 이력 (`CHANGELOG.md`)](CHANGELOG.md)

---

## 1. 🎯 프로젝트 목표 및 아키텍처

- **One Skill = One Module = One `.jar`**: 각 기술은 `modules/<skill-name>` 하위의 독립 서브모듈로 개발되며, 개별 `*-4.0.0.jar` 아티팩트로 패키징됩니다.
- **Zero 3rd-Party Runtime Dependency**: 외부 라이브러리 충돌이나 전이 취약점(CVE) 없이 타 프로젝트 클래스패스에 단독으로 추가해 즉시 사용할 수 있습니다.
- **28 Domain Starter Bundles (`starters/*`)**: 기존 8대 Starter + 신규 20대 도메인 그룹(`G01`~`G20`, **각 50모듈 통합**)에 통합 파사드(`*Kit`)와 개별 `README.md`를 함께 제공합니다.
- **Wiki-First Thinking**: 모든 기술 설계와 모듈 카탈로그, 애자일 일정 관리는 중앙 정본 위키(SSOT)를 먼저 설계·갱신한 뒤 구현합니다.

```mermaid
flowchart LR
    subgraph MSP["multi-skill-plugin v4.0.0 (1,360 Standalone JARs)"]
        M["modules/* (1,332 Single-Skill Modules)"]
        S["starters/* (28 Domain Starter Bundles)"]
    end

    M -->|"개별 JAR (Zero-Dep)"| App["외부 Java 21 애플리케이션"]
    S -->|"도메인 통합 *Kit JAR"| App
```

---

## 2. 📦 설치 및 사용 방법 (JitPack / Gradle / Standalone JAR)

> 실전 코드 예제 및 트러블슈팅은 **[docs/USAGE_GUIDE.md](docs/USAGE_GUIDE.md)**를 참고하세요.

### 방법 A. JitPack 원격 Maven 저장소로 즉시 임포트 (권장)
```groovy
repositories {
    mavenCentral()
    maven { url 'https://jitpack.io' }
}

dependencies {
    // 1) 필요한 단일 기술 모듈만 선택 참조
    implementation 'com.github.rlaguswls13.multi-skill-plugin:skill-jwt-lite:v4.0.0'
    implementation 'com.github.rlaguswls13.multi-skill-plugin:skill-fin-option-black-scholes-calc:v4.0.0'

    // 2) 또는 도메인 통합 Starter 번들 참조 (G01~G20 각 50모듈 통합)
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-crypto-pki:v4.0.0'
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-fintech-ledger:v4.0.0'
}
```

### 방법 B. 로컬 빌드 및 개별 `.jar` 추출
```bash
# 특정 단일 모듈 JAR 빌드
./gradlew :modules:<skill-name>:jar
# 산출물: modules/<skill-name>/build/libs/<skill-name>-4.0.0.jar

# 전체 1,360개 모듈 & 스타터 테스트 및 JAR 일괄 빌드
./gradlew test jar

# 로컬 Maven 저장소(~/.m2) 배포
./gradlew :modules:<skill-name>:publishToMavenLocal
```

### 방법 C. GitHub Release 바이너리 다운로드
[Releases](https://github.com/rlaguswls13/multi-skill-plugin/releases) 페이지에서 **`multi-skill-plugin-v4.0.0-standalone-jars.zip`**을 내려받아 원하는 `*-4.0.0.jar` 파일만 프로젝트 `libs/`에 복사해 사용할 수 있습니다.

---

## 3. 🧰 28대 도메인 통합 Starter 번들 (`starters/*`)

### A. 1~2차 코어 도메인 Starter (8대)

| Starter 번들 (`artifactId`) | 통합 파사드 (`*Kit`) | 사용법 문서 | 주요 포함 기술 |
| :--- | :--- | :---: | :--- |
| **`starter-security-auth`** | `SecurityAuthKit` | [README](starters/starter-security-auth/README.md) | AES-256-GCM 암호화, PBKDF2 패스워드 해싱, JWT 발급/검증, XSS/PII 마스킹 |
| **`starter-resilience-concurrency`** | `ResilienceConcurrencyKit` | [README](starters/starter-resilience-concurrency/README.md) | 처리율 제한, 재시도/서킷브레이커, 키 락커, LRU 캐시, SingleFlight, 가상스레드 |
| **`starter-date-time`** | `DateTimeKit` | [README](starters/starter-date-time/README.md) | 한국 법정/대체공휴일, 영업일, 양음력(1900~2100), 타임존, Cron 자연어, D-Day |
| **`starter-observability`** | `ObservabilityKit` | [README](starters/starter-observability/README.md) | W3C/B3 분산추적, 감사로그, 슬로우쿼리, 예외분석, 헬스체크, 프로파일러, 누수탐지 |
| **`starter-http-network`** | `HttpNetworkKit` | [README](starters/starter-http-network/README.md) | RFC 7807 Problem Details, CORS, ETag, RFC 8288 Link 헤더, Bogon/SSRF 방어, CIDR |
| **`starter-sql-data`** | `SqlDataKit` | [README](starters/starter-sql-data/README.md) | 동적 SQL 빌더, 식별자 이스케이프, SQLi 탐지, Keyset Seek 페이징, 샤딩 라우터 |
| **`starter-probabilistic-algo`** | `ProbabilisticAlgoKit` | [README](starters/starter-probabilistic-algo/README.md) | Bloom Filter, HyperLogLog++, T-Digest, Count-Min Sketch, Roaring Bitmap |
| **`starter-string-codec`** | `StringCodecKit` | [README](starters/starter-string-codec/README.md) | Aho-Corasick, KMP, Suffix Array/LCP, VarInt/LEB128, z-base-32, BER-TLV/ASN.1 |

### B. 1,000-Skill 확장 도메인 Starter (`G01`~`G20`, 각 50모듈 통합 = 1,000모듈 완주!)

| 그룹 | Starter 번들 (`artifactId`) | 통합 파사드 (`*Kit`) | 사용법 문서 | 핵심 도메인 영역 (50모듈) |
| :---: | :--- | :--- | :---: | :--- |
| G01 | **`starter-crypto-pki`** | `CryptoPkiKit` | [README](starters/starter-crypto-pki/README.md) | HKDF, PBKDF2, AES-GCM-SIV, ChaCha20, Shamir, WebAuthn, Ed25519, PASETO v4, CSRF |
| G02 | **`starter-http-protocol`** | `HttpProtocolKit` | [README](starters/starter-http-protocol/README.md) | RFC 9111 Cache, Webhook 서명, GraphQL/JSON-RPC, WebSocket, CSP/HSTS, SSRF, Host 가드 |
| G03 | **`starter-network-geo`** | `NetworkGeoKit` | [README](starters/starter-network-geo/README.md) | CIDR 대수, DoH, SPF/DMARC, MQTT/RESP3, H3/S2/PlusCode/Maidenhead, KR TM, KD/R-Tree |
| G04 | **`starter-sql-query`** | `SqlQueryKit` | [README](starters/starter-sql-query/README.md) | 방언 변환, 테넌트/소프트삭제 주입, DDL Diff, EXPLAIN, Outbox, Saga, CDC, MERGE INTO |
| G05 | **`starter-resilience-flow`** | `ResilienceFlowKit` | [README](starters/starter-resilience-flow/README.md) | AIMD/Gradient2/CoDel, Disruptor, Actor, Quorum, Maglev, EWMA LB, Graceful Drain |
| G06 | **`starter-probabilistic-sketch`** | `ProbabilisticSketchKit` | [README](starters/starter-probabilistic-sketch/README.md) | Xor/Ribbon, KLL/DDSketch/HDR, Theta, Welch t-Test, MAB, Naive Bayes, K-Means++, HNSW |
| G07 | **`starter-text-search`** | `TextSearchKit` | [README](starters/starter-text-search/README.md) | 한글 자모/초성/로마자, Porter, Grok/Drain, PII, BPE Tokenizer, LLM Budget, Patience Diff |
| G08 | **`starter-binary-codec`** | `BinaryCodecKit` | [README](starters/starter-binary-codec/README.md) | Protobuf/Avro/Thrift/BSON, QR/Barcode, EXIF/PDF/Classfile, ELF/PE, FP16, BCD, EBCDIC |
| G09 | **`starter-cron-scheduling`** | `CronSchedulingKit` | [README](starters/starter-cron-scheduling/README.md) | RRULE, Watermark, Session/Tumbling Window, MTBF/MTTR, Ramp-Up, Cron 압축, Overtime |
| G10 | **`starter-system-io`** | `SystemIoKit` | [README](starters/starter-system-io/README.md) | FD Limit Probe, Nic Inventory, Shutdown Hook, Pipe Tee, Digest Stream, UStar TAR Writer |
| G11 | **`starter-data-format-diff`** | `DataFormatDiffKit` | [README](starters/starter-data-format-diff/README.md) | TOML, JCS, JSON5/HOCON, YAML, XML C14N, SWIFT MT, HL7 v2, GeoJSON↔WKT, SBOM, SARIF |
| G12 | **`starter-observability-diag`** | `ObservabilityDiagKit` | [README](starters/starter-observability-diag/README.md) | Prometheus, Apdex, OTLP/StatsD, PII 마스커, Diagnostic ZIP, Dead-Man, Log Level, Cardinality |
| G13 | **`starter-event-messaging`** | `EventMessagingKit` | [README](starters/starter-event-messaging/README.md) | CloudEvents, Event Store, CQRS, Saga, CEP, Change Feed, Workflow YAML, Visibility Queue |
| G14 | **`starter-cache-datastruct`** | `CacheDataStructKit` | [README](starters/starter-cache-datastruct/README.md) | S3-FIFO/W-TinyLFU/ARC, SWR, XFetch, Rope, HAMT, RadixSort, ART, Bloom Skip, Slab Arena |
| G15 | **`starter-fintech-ledger`** | `FintechLedgerKit` | [README](starters/starter-fintech-ledger/README.md) | 복식부기, KR 세무/4대보험, OrderBook, VaR/Sharpe, 시산표, GiftCard, 채권 YTM, Black-Scholes |
| G16 | **`starter-validation-policy`** | `ValidationPolicyKit` | [README](starters/starter-validation-policy/README.md) | RBAC/ABAC/ReBAC, GDPR, K-익명성, BiDi Trojan, LDAP 이스케이프, XPath/CSV/Redirect, OPA-Lite |
| G17 | **`starter-graph-math`** | `GraphMathKit` | [README](starters/starter-graph-math/README.md) | Dijkstra/A*/Dinic/MCMF/Hungarian, PageRank, SVD/FFT/RK4, Convex Hull, CRT, Savitzky-Golay, DTW |
| G18 | **`starter-dsl-template`** | `DslTemplateKit` | [README](starters/starter-dsl-template/README.md) | Pratt/CEL/JMESPath/jq, Handlebars/Jinja/MJML/MyBatis, PEG/NFA, Dockerfile/GHA, Maven/POM/INI |
| G19 | **`starter-testing-chaos`** | `TestingChaosKit` | [README](starters/starter-testing-chaos/README.md) | Time-Travel Clock, Property Fuzz, Mock HTTP/SMTP/DNS/JWKS/Webhook, ReDoS, CDF Plot, Disk-Full |
| G20 | **`starter-cloud-config`** | `CloudConfigKit` | [README](starters/starter-cloud-config/README.md) | Feature Flag, ARN, K8s, S3 V4, SWIM, Blue/Green, Failover, Dual-Key Rotation, Release Auditor |

---

## 4. 🌿 Git Flow 브랜치 전략 & CI/CD

- **3계층 Git Flow**: `main` ← `feature/<기능명>` ← `sub/<기능명>/<세부작업>` (`--no-ff` 병합)
- **GitHub Actions CI**: [`.github/workflows/ci.yml`](.github/workflows/ci.yml) — `ubuntu-latest` + JDK 21 Temurin (`actions/checkout@v7`, `actions/setup-java@v6`) 환경에서 전 **1,332개 모듈 + 28대 Starter = 1,360개 Standalone JAR** JUnit 5 테스트 및 산출물 수량 자동 검증
- **JitPack 연동**: [`jitpack.yml`](jitpack.yml) — 태그(`v4.0.0` 등) 기반 Maven/Gradle 원격 임포트 지원

---

## 5. 📋 변경 이력 & 문서

- [📘 전체 사용법 가이드 & 퀵스타트 (`docs/USAGE_GUIDE.md`)](docs/USAGE_GUIDE.md)
- [📋 릴리스 변경 이력 (`CHANGELOG.md`)](CHANGELOG.md)
- [🏷️ GitHub Releases](https://github.com/rlaguswls13/multi-skill-plugin/releases)
