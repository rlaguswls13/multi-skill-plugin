# 🌐 starter-http-protocol

> **HTTP & Web Protocol Starter Bundle — RFC 9111 Cache-Control, RFC 9110 Accept-Language, IETF Idempotency-Key, Multi-Provider Webhook Signatures (GitHub/Stripe/Slack), and W3C Trace Context**

Zero-dependency Java 21 domain starter aggregating 5 production-grade HTTP protocol modules behind the unified `HttpProtocolKit` facade.

## Included Modules
| Module | Package | Capability |
|---|---|---|
| `skill-http-cache-control-rfc9111-parser` | `com.msp.http.cachecontrol` | RFC 9111 `Cache-Control` parser, builder, shared/private freshness & SWR evaluator |
| `skill-http-accept-language-negotiator` | `com.msp.http.acceptlang` | RFC 9110 `Accept-Language` parser, `q=0.0..1.0` ordering, prefix fallback & wildcard matching |
| `skill-http-idempotency-key-handler` | `com.msp.http.idempotency` | IETF `Idempotency-Key` state machine (`409` conflict, `422` payload mismatch, replay, TTL) |
| `skill-http-webhook-signature-verifier` | `com.msp.http.webhooksig` | Constant-time HMAC-SHA256 sign/verify for GitHub, Stripe (multi-`v1` + replay window), Slack |
| `skill-http-traceparent-w3c-codec` | `com.msp.http.traceparent` | W3C Trace Context `traceparent` / `tracestate` parser, validator, generator & child span codec |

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
```

## Standalone Single-Skill JAR Extraction
Need only one skill without the entire starter bundle? Build and copy its standalone zero-dependency JAR:
```powershell
.\gradlew.bat :modules:skill-http-webhook-signature-verifier:jar
# Output: modules/skill-http-webhook-signature-verifier/build/libs/skill-http-webhook-signature-verifier-2.0.0.jar
```
