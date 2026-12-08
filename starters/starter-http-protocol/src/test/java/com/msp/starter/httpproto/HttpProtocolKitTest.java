package com.msp.starter.httpproto;

import com.msp.http.acceptlang.NegotiationResult;
import com.msp.http.cachecontrol.CacheControl;
import com.msp.http.cachecontrol.CacheFreshnessResult;
import com.msp.http.idempotency.CachedHttpResponse;
import com.msp.http.idempotency.IdempotencyDecision;
import com.msp.http.idempotency.IdempotencyKeyManager;
import com.msp.http.traceparent.TraceContext;
import com.msp.http.traceparent.TraceParent;
import com.msp.http.webhooksig.WebhookSignatureVerifier;
import com.msp.http.webhooksig.WebhookVerificationResult;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HttpProtocolKitTest {

    @Test
    void cacheControlParseBuildAndEvaluateThroughFacade() {
        CacheControl cc = HttpProtocolKit.cacheControlBuilder()
                .isPublic(true)
                .maxAge(60)
                .sMaxAge(300)
                .staleWhileRevalidate(30)
                .build();

        CacheFreshnessResult cdnFresh = HttpProtocolKit.evaluateCacheFreshness(cc.toHeaderValue(), 120, true);
        assertTrue(cdnFresh.isFresh());
        assertEquals(180L, cdnFresh.remainingFreshSeconds());

        CacheFreshnessResult browserSwr = HttpProtocolKit.evaluateCacheFreshness(cc.toHeaderValue(), 75, false);
        assertEquals(CacheFreshnessResult.FreshnessStatus.STALE_WHILE_REVALIDATE, browserSwr.status());
    }

    @Test
    void acceptLanguageNegotiationThroughFacade() {
        NegotiationResult res = HttpProtocolKit.negotiateLanguage(
                "ko-KR, ko;q=0.9, en-US;q=0.8",
                List.of("en", "ko", "ja"),
                "en"
        );
        assertEquals("ko", res.matchedLocale());
        assertEquals(NegotiationResult.MatchType.PREFIX_FALLBACK, res.matchType());
    }

    @Test
    void idempotencyLifecycleThroughFacade() {
        IdempotencyKeyManager manager = HttpProtocolKit.newIdempotencyManager(Duration.ofMinutes(5));
        String fp = HttpProtocolKit.idempotencyFingerprint("POST", "/api/orders", "{\"qty\":2}");

        assertEquals(IdempotencyDecision.Action.PROCEED, manager.acquire("req-42", fp).action());
        assertEquals(409, manager.acquire("req-42", fp).suggestedHttpStatus());

        manager.complete("req-42", new CachedHttpResponse(201, Map.of("Location", "/api/orders/9"), "{\"id\":9}"));
        IdempotencyDecision replay = manager.acquire("req-42", fp);
        assertEquals(IdempotencyDecision.Action.REPLAY, replay.action());
        assertEquals(201, replay.suggestedHttpStatus());

        String differentFp = HttpProtocolKit.idempotencyFingerprint("POST", "/api/orders", "{\"qty\":99}");
        assertEquals(422, manager.acquire("req-42", differentFp).suggestedHttpStatus());
    }

    @Test
    void multiProviderWebhookVerificationThroughFacade() {
        String ghPayload = "{\"ref\":\"refs/heads/main\"}";
        String ghSig = HttpProtocolKit.signGitHubWebhook("gh_sec", ghPayload);
        assertTrue(HttpProtocolKit.verifyGitHubWebhook("gh_sec", ghPayload, ghSig).valid());

        Instant fixedNow = Instant.ofEpochSecond(1_750_000_000L);
        WebhookSignatureVerifier verifier = HttpProtocolKit.newWebhookVerifier(Clock.fixed(fixedNow, ZoneOffset.UTC));

        long ts = fixedNow.getEpochSecond() - 15;
        String stripeSig = verifier.signStripe("whsec_1", ts, "{\"type\":\"charge.succeeded\"}");
        WebhookVerificationResult stripeRes = verifier.verifyStripe("whsec_1", "{\"type\":\"charge.succeeded\"}", stripeSig);
        assertTrue(stripeRes.valid());

        String slackSig = verifier.signSlack("slack_sec", ts, "text=hello");
        WebhookVerificationResult slackRes = verifier.verifySlack("slack_sec", String.valueOf(ts), "text=hello", slackSig);
        assertTrue(slackRes.valid());
    }

    @Test
    void w3cTraceContextPropagationThroughFacade() {
        TraceParent root = HttpProtocolKit.generateTraceParent(true);
        TraceContext incoming = HttpProtocolKit.parseTraceContext(root.toHeaderValue(), "edge=v1");
        TraceContext downstream = incoming.createChild().withState("billing", "span2");

        assertEquals(root.traceId(), downstream.traceParent().traceId());
        assertNotEquals(root.parentId(), downstream.traceParent().parentId());
        assertEquals("billing=span2,edge=v1", downstream.traceState().toHeaderValue());
    }

    @Test
    void endToEndApiGatewayWebhookPipeline() {
        // 1. Verify incoming GitHub webhook signature
        String body = "{\"delivery\":\"evt_9001\",\"action\":\"completed\"}";
        String sig = HttpProtocolKit.signGitHubWebhook("gateway-secret", body);
        assertTrue(HttpProtocolKit.verifyGitHubWebhook("gateway-secret", body, sig).valid());

        // 2. Establish downstream W3C trace context
        TraceParent childSpan = HttpProtocolKit.deriveChildTraceParent(
                "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
        assertEquals("4bf92f3577b34da6a3ce929d0e0e4736", childSpan.traceId());

        // 3. Negotiate response locale
        String locale = HttpProtocolKit.negotiateBestLocale("ja-JP, en;q=0.7", List.of("ko", "ja", "en"), "en");
        assertEquals("ja", locale);

        // 4. Deduplicate webhook delivery using Idempotency-Key
        IdempotencyKeyManager idem = HttpProtocolKit.newIdempotencyManager(Duration.ofHours(1));
        String fp = HttpProtocolKit.idempotencyFingerprint("POST", "/webhooks/github", body);
        assertEquals(IdempotencyDecision.Action.PROCEED, idem.acquire("evt_9001", fp).action());
        idem.complete("evt_9001", CachedHttpResponse.of(200, "{\"locale\":\"ja\"}"));
        assertEquals(IdempotencyDecision.Action.REPLAY, idem.acquire("evt_9001", fp).action());

        // 5. Confirm webhook response is marked non-cacheable
        CacheFreshnessResult freshness = HttpProtocolKit.evaluateCacheFreshness("no-store", 0, true);
        assertFalse(freshness.isStorable());
    }
}
