# 🌐 starter-http-protocol

> **HTTP & Web Protocol Starter Bundle — RFC 9111 Cache-Control, RFC 9110 Accept-Language, IETF Idempotency-Key, Multi-Provider Webhook Signatures (GitHub/Stripe/Slack), and W3C Trace Context**

Zero-dependency Java 21 domain starter aggregating **15 production-grade HTTP protocol modules** (Batch 1 + Batch 2 + Batch 3) behind the unified `HttpProtocolKit` facade.

## Included Modules

### Batch 1
| Module | Package | Capability |
|---|---|---|
| `skill-http-cache-control-rfc9111-parser` | `com.msp.http.cachecontrol` | RFC 9111 `Cache-Control` parser, builder, shared/private freshness & SWR evaluator |
| `skill-http-accept-language-negotiator` | `com.msp.http.acceptlang` | RFC 9110 `Accept-Language` parser, `q=0.0..1.0` ordering, prefix fallback & wildcard matching |
| `skill-http-idempotency-key-handler` | `com.msp.http.idempotency` | IETF `Idempotency-Key` state machine (`409` conflict, `422` payload mismatch, replay, TTL) |
| `skill-http-webhook-signature-verifier` | `com.msp.http.webhooksig` | Constant-time HMAC-SHA256 sign/verify for GitHub, Stripe (multi-`v1` + replay window), Slack |
| `skill-http-traceparent-w3c-codec` | `com.msp.http.traceparent` | W3C Trace Context `traceparent` / `tracestate` parser, validator, generator & child span codec |

### Batch 2
| Module | Package | Capability |
|---|---|---|
| `skill-http-accept-encoding-negotiator` | `com.msp.http.acceptenc` | RFC 9110 `Accept-Encoding` (`br`, `zstd`, `gzip`, `deflate`, `identity`, `*`, `q=0`) negotiator |
| `skill-http-vary-header-cache-key` | `com.msp.http.varykey` | RFC 9110 `Vary` parser (`*` uncacheable check) & canonical SHA-256 request cache key builder |
| `skill-http-content-disposition-rfc6266` | `com.msp.http.contentdisp` | RFC 6266 / RFC 5987 `Content-Disposition` (`inline`/`attachment`, ASCII fallback + UTF-8 `filename*`) |
| `skill-http-content-range-rfc9110-codec` | `com.msp.http.contentrange` | RFC 9110 `Content-Range` (`bytes 0-499/1234`, `bytes */1234`, `bytes 0-499/*`) codec & validator |
| `skill-http-prefer-header-rfc7240-parser` | `com.msp.http.prefer` | RFC 7240 `Prefer` & `Preference-Applied` parser (`respond-async`, `return`, `wait`, `handling`, params) |

### Batch 3
| Module | Package | Capability |
|---|---|---|
| `skill-http-retry-after-header-parser` | `com.msp.http.retryafter` | RFC 9110 `Retry-After` (`delay-seconds` & IMF-fixdate) parser, builder, `Clock` wait `Duration` & max-wait clamping |
| `skill-http-warning-deprecation-sunset` | `com.msp.http.sunset` | RFC 8594 `Sunset` & RFC 9745 `Deprecation` builder/parser, `Link: <url>; rel="sunset"`, days-until-sunset evaluator |
| `skill-http-rate-limit-ietf-headers` | `com.msp.http.ratelimitheader` | IETF `RateLimit-*` (`Limit`, `Remaining`, `Reset`, `Policy`) & legacy `X-RateLimit-*` builder/parser |
| `skill-http-webhook-replay-window-guard` | `com.msp.http.webhookreplay` | Webhook `±5m` timestamp tolerance window + bounded TTL delivery-ID replay cache (`isFreshAndRecord`) |
| `skill-http-graphql-query-lite-parser` | `com.msp.http.graphqlguard` | Lightweight GraphQL lexer/analyzer for nesting depth, field/alias counts, complexity cost & cyclic fragment DoS guard |

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-http-protocol:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-http-protocol:2.0.0'
}
```

## Quick Start (`HttpProtocolKit`)
```java
import com.msp.http.idempotency.CachedHttpResponse;
import com.msp.starter.httpproto.HttpProtocolKit;

import java.time.Duration;
import java.util.List;

// 1. RFC 9111 Cache-Control Freshness Evaluation
var cacheResult = HttpProtocolKit.evaluateCacheFreshness(
        "public, max-age=60, s-maxage=300, stale-while-revalidate=30", 120, true);
// -> FRESH (sharedCache uses s-maxage=300, remaining=180s)

// 2. RFC 9110 Accept-Language Negotiation
var lang = HttpProtocolKit.negotiateLanguage(
        "ko-KR, ko;q=0.9, en-US;q=0.8", List.of("en", "ko", "ja"), "en");
// -> matchedLocale="ko", matchType=PREFIX_FALLBACK

// 3. IETF Idempotency-Key Management
var idem = HttpProtocolKit.newIdempotencyManager(Duration.ofMinutes(10));
String fp = HttpProtocolKit.idempotencyFingerprint("POST", "/v1/payments", "{\"amount\":5000}");
var decision = idem.acquire("pay-key-001", fp); // PROCEED (200)
idem.complete("pay-key-001", CachedHttpResponse.of(201, "{\"status\":\"PAID\"}"));
var replay = idem.acquire("pay-key-001", fp);   // REPLAY (201)

// 4. Multi-Provider Webhook Signature Verification (GitHub / Stripe / Slack)
String ghSig = HttpProtocolKit.signGitHubWebhook("my-secret", "{\"action\":\"opened\"}");
boolean ghOk = HttpProtocolKit.verifyGitHubWebhook("my-secret", "{\"action\":\"opened\"}", ghSig).valid();

// 5. W3C Trace Context Propagation
var child = HttpProtocolKit.parseTraceContext(
        "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",
        "rojo=00f067aa0ba902b7"
).createChild().withState("gateway", "edge-1");

// 6. RFC 9110 Accept-Encoding Negotiation (Batch 2)
var enc = HttpProtocolKit.negotiateEncoding("br;q=0, zstd;q=0.9, gzip;q=0.8", List.of("br", "zstd", "gzip"));
// -> selectedEncoding="zstd", toContentEncodingHeader()="zstd"

// 7. RFC 9110 Vary-Aware SHA-256 Cache Key (Batch 2)
var cacheKey = HttpProtocolKit.buildVaryCacheKey(
        "GET", "/cdn/app.js", "Accept-Encoding, Accept-Language",
        Map.of("Accept-Encoding", "zstd", "Accept-Language", "ko-KR"));
// -> cacheable=true, 64-char SHA-256 hex key

// 8. RFC 6266 / RFC 5987 Content-Disposition (Batch 2)
String dispHeader = HttpProtocolKit.attachmentDisposition("2026년_보고서.pdf").toHeaderValue();
// -> attachment; filename="2026_.pdf"; filename*=UTF-8''2026%EB%85%84_%EB%B3%B4%EA%B3%A0%EC%84%9C.pdf

// 9. RFC 9110 Content-Range Codec (Batch 2)
var range = HttpProtocolKit.evaluateByteRange(0, 499, 1234);
// -> "bytes 0-499/1234" (HTTP 206, rangeLength=500)

// 10. RFC 7240 Prefer & Preference-Applied (Batch 2)
var applied = HttpProtocolKit.buildPreferenceApplied(
        "respond-async, return=minimal, wait=10", List.of("return", "wait"));
// -> "return=minimal, wait=10"

// 11. RFC 9110 Retry-After Wait Calculation (Batch 3)
Duration wait = HttpProtocolKit.computeRetryAfterWait(
        "Mon, 01 Jun 2026 12:03:00 GMT", Clock.systemUTC(), Duration.ofSeconds(120));

// 12. RFC 8594 Sunset & Deprecation Lifecycle Headers (Batch 3)
Map<String, String> lifecycle = HttpProtocolKit.apiLifecycleBuilder()
        .deprecatedNow()
        .sunsetAt(Instant.parse("2026-12-31T23:59:59Z"))
        .sunsetLink("https://api.example.com/docs/v2-migration")
        .build().toHttpHeaders();

// 13. IETF RateLimit & Legacy X-RateLimit-* Headers (Batch 3)
Map<String, String> rateLimit = HttpProtocolKit.rateLimitHeadersBuilder()
        .limit(100).remaining(25).resetSeconds(42).addPolicy(100, 60)
        .build().toIetfHeaders();

// 14. Webhook Replay Window & Nonce Guard (Batch 3)
var replayGuard = HttpProtocolKit.newWebhookReplayGuard(Duration.ofMinutes(5), Clock.systemUTC());
boolean fresh = replayGuard.isFreshAndRecord("evt_9001", Instant.now());

// 15. Lightweight GraphQL DoS Guard (Batch 3)
var gqlDecision = HttpProtocolKit.evaluateGraphQlQuery("{ user { id posts { title } } }");
// -> allowed=true, maxDepth=3, fieldCount=4, aliasCount=0
```

## Standalone Single-Skill JAR Extraction
Need only one skill without the entire starter bundle? Build and copy its standalone zero-dependency JAR:
```powershell
.\gradlew.bat :modules:skill-http-webhook-signature-verifier:jar
# Output: modules/skill-http-webhook-signature-verifier/build/libs/skill-http-webhook-signature-verifier-2.0.0.jar
```


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-http-jsonrpc2-envelope-codec` (`com.msp.http.jsonrpc2`) — JSON-RPC 2.0 request/notification/success/error envelope codec
- `skill-http-ndjson-stream-reader-writer` (`com.msp.http.ndjson`) — NDJSON streaming reader & writer codec
- `skill-http-hal-hateoas-link-builder` (`com.msp.http.hal`) — HAL (`application/hal+json`) `_links`/`_embedded` builder
- `skill-http-jsonapi-document-formatter` (`com.msp.http.jsonapi`) — JSON:API 1.1 resource/collection/relationships/errors formatter
- `skill-http-odata-filter-query-parser` (`com.msp.http.odata`) — OData v4 `$filter` expression parser & evaluator


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-http-rsql-fiql-query-parser` | `RsqlFiqlQueryParser` | RSQL/FIQL REST 필터 쿼리 AST 파서 및 평가기 |
| 22 | `skill-http-uri-template-rfc6570-expander` | `UriTemplateExpander` | RFC 6570 URI Template(Levels 1~4) 확장기 |
| 23 | `skill-http-form-urlencoded-strict-codec` | `FormUrlEncodedCodec` | `application/x-www-form-urlencoded` 엄격 인코더/디코더 |
| 24 | `skill-http-multipart-byteranges-builder` | `MultipartByteRangesCodec` | RFC 9110 `multipart/byteranges` HTTP 206 빌더/파서 |
| 25 | `skill-http-chunked-transfer-codec` | `ChunkedTransferCodec` | HTTP/1.1 `Transfer-Encoding: chunked` + 트레일러 코덱 |

```java
// RSQL, RFC 6570 URI Template, Chunked Transfer Facade 사용 예시
boolean ok = HttpProtocolKit.matchesRsqlQuery("status==ACTIVE;amount=ge=100", record);
String uri = HttpProtocolKit.expandUriTemplate("/v1/users/{id}{?lang}", Map.of("id", 7, "lang", "ko"));
byte[] wire = HttpProtocolKit.encodeChunkedTransfer(body, 1024, Map.of("X-Checksum", "sha256"));
```


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-http-websocket-frame-rfc6455-codec`: RFC 6455 WebSocket 바이너리 프레임 인코더/디코더 (`HttpProtocolKit.encodeWebSocketFrame()`, `decodeWebSocketFrame()`)
- `skill-http-websocket-handshake-key`: RFC 6455 `Sec-WebSocket-Key` / `Sec-WebSocket-Accept` 핸드셰이크 키 검증 (`HttpProtocolKit.computeWebSocketAccept()`)
- `skill-http-csp-policy-builder-validator`: CSP Level 3 헤더 빌더·파서 및 보안 감사 (`HttpProtocolKit.newCspPolicyBuilder()`)
- `skill-http-hsts-preload-header-builder`: RFC 6797 HSTS 헤더 빌더 및 Preload 적격성 검사 (`HttpProtocolKit.recommendedHstsPreload()`)
- `skill-http-permissions-policy-builder`: W3C `Permissions-Policy` 구조화 헤더 빌더·파서 (`HttpProtocolKit.newPermissionsPolicyBuilder()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-http-referrer-policy-evaluator`: `HttpProtocolKit.evaluateReferrerPolicy(...)` — Referrer-Policy 정책별 Referer 헤더 정제기
- `skill-http-baggage-w3c-header-codec`: `HttpProtocolKit.parseW3cBaggage(...)` / `serializeW3cBaggage(...)` — W3C Baggage 분산 컨텍스트 헤더 코덱
- `skill-http-server-timing-header-builder`: `HttpProtocolKit.newServerTimingBuilder()` — W3C Server-Timing 성능 계측 응답 헤더 빌더
- `skill-http-early-hints-103-link-builder`: `HttpProtocolKit.newEarlyHintsLinkBuilder()` — HTTP 103 Early Hints preload/preconnect 헤더 빌더
- `skill-http-robots-txt-rule-matcher`: `HttpProtocolKit.parseRobotsTxt(...)` — RFC 9309 robots.txt Allow/Disallow/Crawl-delay 매처


## Batch 8 Expansion (Modules #36–#40)
- `skill-http-sitemap-xml-stream-builder`: `HttpProtocolKit.buildSitemapXml(...)` — 대용량 `sitemap.xml` & `sitemapindex.xml` 스트리밍 빌더
- `skill-http-rss-atom-feed-parser`: `HttpProtocolKit.parseRssOrAtomFeed(...)` — XXE 차단 RSS 2.0 / Atom 1.0 피드 파서 및 빌더
- `skill-http-opengraph-meta-extractor`: `HttpProtocolKit.extractOpenGraphMeta(...)` — HTML OpenGraph(`og:*`), Twitter Card, `<title>`, canonical 추출기
- `skill-http-api-version-header-router`: `HttpProtocolKit.newStandardApiVersionRouter(...)` — Path/Header/Accept/Query API 버전 라우팅 해석기
- `skill-http-path-pattern-ant-matcher`: `HttpProtocolKit.newAntPathMatcher(...)` — Ant/Spring 스타일 URL 패턴 매칭(`?`/`*`/`**`/`{var}`) 및 변수 추출기

## Batch 9 Expansion (Modules #41–#45)
- `skill-http-host-header-whitelist-guard`: `HttpProtocolKit.newHostHeaderGuard(...)` — Host Header Injection 방어 화이트리스트 검증기
- `skill-http-ssrf-url-target-validator`: `HttpProtocolKit.newSsrfUrlValidator(...)` — SSRF 방어용 사설IP·메타데이터·스킴 URL 검증기
- `skill-http-proxy-pac-rule-evaluator`: `HttpProtocolKit.newProxyBypassEvaluator(...)` — `NO_PROXY` 도메인·와일드카드·CIDR 프록시 우회 평가기
- `skill-http-circuit-aware-retry-policy`: `HttpProtocolKit.newHttpRetryPolicy(...)` — HTTP 상태코드(429/502/503/504)·서킷브레이커 연동 재시도 결정 엔진
- `skill-http-status-code-rfc9110-catalog`: `HttpProtocolKit.lookupHttpStatus(code)` — RFC 9110 HTTP 상태코드 메타데이터·캐시·재시도 가능 판별 카탈로그

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-http-media-type-matcher-parser`: `HttpProtocolKit.negotiateMediaType(...)` — RFC 9110 Media Type 파라미터·와일드카드·q값 협상 매처
- `skill-http-date-imf-fixdate-codec`: `HttpProtocolKit.formatImfFixdate(...)` / `parseHttpDate(...)` — IMF-fixdate / RFC 850 / asctime 날짜 코덱
- `skill-http-basic-realm-challenge-builder`: `HttpProtocolKit.parseWwwAuthenticate(...)` — `WWW-Authenticate` 다중 스킴 챌린지 빌더/파서
- `skill-http-client-hints-header-parser`: `HttpProtocolKit.parseClientHints(headers)` — `Sec-CH-UA` Client Hints 구조화 헤더 파서
- `skill-http-request-fingerprinter-hash`: `HttpProtocolKit.fingerprintHttpRequest(...)` — 메서드·경로·쿼리·헤더 정규화 SHA-256 핑거프린터
