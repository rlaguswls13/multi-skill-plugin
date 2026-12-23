package com.msp.starter.httpproto;

import com.msp.http.acceptenc.EncodingNegotiationResult;
import com.msp.http.acceptlang.NegotiationResult;
import com.msp.http.cachecontrol.CacheControl;
import com.msp.http.cachecontrol.CacheFreshnessResult;
import com.msp.http.contentdisp.ContentDisposition;
import com.msp.http.contentdisp.DispositionType;
import com.msp.http.contentrange.ContentRange;
import com.msp.http.graphqlguard.GraphQlGuardDecision;
import com.msp.http.graphqlguard.GraphQlGuardPolicy;
import com.msp.http.idempotency.CachedHttpResponse;
import com.msp.http.idempotency.IdempotencyDecision;
import com.msp.http.idempotency.IdempotencyKeyManager;
import com.msp.http.prefer.HandlingPreference;
import com.msp.http.prefer.PreferHeader;
import com.msp.http.prefer.PreferenceAppliedHeader;
import com.msp.http.prefer.ReturnPreference;
import com.msp.http.ratelimitheader.RateLimitHeaders;
import com.msp.http.retryafter.RetryAfterHeader;
import com.msp.http.sunset.ApiLifecycleHeaders;
import com.msp.http.sunset.ApiLifecycleStatus;
import com.msp.http.traceparent.TraceContext;
import com.msp.http.traceparent.TraceParent;
import com.msp.http.varykey.CacheKeyResult;
import com.msp.http.webhookreplay.ReplayCheckStatus;
import com.msp.http.webhookreplay.WebhookReplayWindowGuard;
import com.msp.http.webhooksig.WebhookSignatureVerifier;
import com.msp.http.webhooksig.WebhookVerificationResult;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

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

    @Test
    void acceptEncodingNegotiationThroughFacade() {
        EncodingNegotiationResult res = HttpProtocolKit.negotiateEncoding(
                "br;q=0, zstd;q=0.9, gzip;q=0.8",
                List.of("br", "zstd", "gzip", "identity")
        );
        assertTrue(res.acceptable());
        assertEquals(Optional.of("zstd"), res.selectedEncoding());
        assertEquals(Optional.of("zstd"), res.toContentEncodingHeader());
    }

    @Test
    void varyHeaderCacheKeyGenerationThroughFacade() {
        CacheKeyResult k1 = HttpProtocolKit.buildVaryCacheKey(
                "GET", "/cdn/bundle.js", "Accept-Encoding, Accept-Language",
                Map.of("Accept-Encoding", "br", "Accept-Language", "ko-KR")
        );
        CacheKeyResult k2 = HttpProtocolKit.buildVaryCacheKey(
                "get", "/cdn/bundle.js", "accept-language, accept-encoding",
                Map.of("accept-language", "ko-KR", "accept-encoding", "br")
        );
        assertTrue(k1.cacheable());
        assertEquals(k1.sha256Hex(), k2.sha256Hex());

        CacheKeyResult uncacheable = HttpProtocolKit.buildVaryCacheKey("GET", "/cdn/bundle.js", "*", Map.of());
        assertFalse(uncacheable.cacheable());
    }

    @Test
    void contentDispositionUtf8DownloadThroughFacade() {
        ContentDisposition built = HttpProtocolKit.attachmentDisposition("분기별_리포트.xlsx");
        String header = built.toHeaderValue();
        ContentDisposition parsed = HttpProtocolKit.parseContentDisposition(header);

        assertEquals(DispositionType.ATTACHMENT, parsed.type());
        assertEquals(Optional.of("분기별_리포트.xlsx"), parsed.effectiveFilename());
    }

    @Test
    void contentRangeEvaluationAndParsingThroughFacade() {
        ContentRange partial = HttpProtocolKit.evaluateByteRange(0, 499, 1234);
        assertEquals("bytes 0-499/1234", partial.toHeaderValue());
        assertEquals(206, partial.suggestedHttpStatus());
        assertEquals(OptionalLong.of(500L), partial.rangeLength());

        ContentRange parsed = HttpProtocolKit.parseContentRange("bytes */1234");
        assertTrue(parsed.isUnsatisfied());
        assertEquals(416, parsed.suggestedHttpStatus());
    }

    @Test
    void preferAndPreferenceAppliedThroughFacade() {
        PreferHeader prefer = HttpProtocolKit.parsePrefer(
                "respond-async, return=minimal, wait=15, handling=lenient"
        );
        assertTrue(prefer.respondAsync());
        assertEquals(Optional.of(ReturnPreference.MINIMAL), prefer.returnPreference());
        assertEquals(OptionalLong.of(15L), prefer.waitSeconds());
        assertEquals(Optional.of(HandlingPreference.LENIENT), prefer.handlingPreference());

        PreferenceAppliedHeader applied = HttpProtocolKit.buildPreferenceApplied(
                prefer.toHeaderValue(), List.of("return", "wait")
        );
        assertEquals("return=minimal, wait=15", applied.toHeaderValue());
    }

    @Test
    void endToEndCdnFileDownloadPipelineBatch2() {
        // 1. Negotiate compression encoding
        String enc = HttpProtocolKit.negotiateBestEncoding("gzip, br;q=1.0", List.of("br", "gzip")).orElseThrow();
        assertEquals("br", enc);

        // 2. Compute Vary-aware CDN cache key
        CacheKeyResult cacheKey = HttpProtocolKit.buildVaryCacheKey(
                "GET", "/files/annual-report.pdf", "Accept-Encoding",
                Map.of("Accept-Encoding", enc)
        );
        assertTrue(cacheKey.cacheable());
        assertEquals(64, cacheKey.sha256Hex().length());

        // 3. Build partial Content-Range response header
        ContentRange range = HttpProtocolKit.evaluateByteRange(0, 1023, 5000);
        assertEquals("bytes 0-1023/5000", range.toHeaderValue());

        // 4. Build UTF-8 safe Content-Disposition header
        String disp = HttpProtocolKit.attachmentDisposition("연간_보고서.pdf").toHeaderValue();
        assertTrue(disp.contains("filename*=UTF-8''"));

        // 5. Honor client Prefer header
        PreferenceAppliedHeader applied = HttpProtocolKit.buildPreferenceApplied(
                "return=representation, wait=5", List.of("return")
        );
        assertEquals("return=representation", applied.toHeaderValue());
    }

    @Test
    void retryAfterHeaderWaitComputationThroughFacade() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-01T12:00:00Z"), ZoneOffset.UTC);

        Duration waitFromDate = HttpProtocolKit.computeRetryAfterWait(
                "Mon, 01 Jun 2026 12:03:00 GMT", clock, Duration.ofSeconds(120)
        );
        assertEquals(Duration.ofSeconds(120), waitFromDate);

        RetryAfterHeader built = HttpProtocolKit.retryAfterSeconds(45);
        assertEquals("45", built.toHeaderValue());
        assertEquals(Duration.ofSeconds(45), built.computeWaitDuration(clock));
    }

    @Test
    void apiLifecycleSunsetAndDeprecationThroughFacade() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T00:00:00Z"), ZoneOffset.UTC);

        Map<String, String> headers = HttpProtocolKit.apiLifecycleBuilder()
                .deprecatedAt(Instant.parse("2026-06-01T00:00:00Z"))
                .sunsetAt(Instant.parse("2026-07-01T00:00:00Z"))
                .sunsetLink("https://api.example.com/v2-migration")
                .build()
                .toHttpHeaders();

        ApiLifecycleHeaders parsed = HttpProtocolKit.parseApiLifecycle(headers);
        assertTrue(parsed.isDeprecated(clock));
        assertEquals(ApiLifecycleStatus.DEPRECATED, parsed.evaluateStatus(clock));
        assertEquals(OptionalLong.of(16L), parsed.daysUntilSunset(clock));
        assertEquals(Optional.of("https://api.example.com/v2-migration"), parsed.sunsetLink());
    }

    @Test
    void rateLimitIetfAndLegacyHeadersThroughFacade() {
        Map<String, String> ietf = HttpProtocolKit.rateLimitHeadersBuilder()
                .limit(100)
                .remaining(0)
                .resetSeconds(30)
                .addPolicy(100, 60)
                .build()
                .toIetfHeaders();

        RateLimitHeaders parsed = HttpProtocolKit.parseRateLimitHeaders(ietf);
        assertTrue(parsed.isExhausted());
        assertEquals(100, parsed.limit());
        assertEquals(30, parsed.resetSeconds());
        assertEquals(1, parsed.policies().size());
    }

    @Test
    void webhookReplayWindowGuardThroughFacade() {
        Instant now = Instant.parse("2026-06-01T12:00:00Z");
        WebhookReplayWindowGuard guard = HttpProtocolKit.newWebhookReplayGuard(
                Duration.ofMinutes(5), Clock.fixed(now, ZoneOffset.UTC)
        );

        assertTrue(guard.isFreshAndRecord("deliv-77", now.minusSeconds(20)));
        assertEquals(ReplayCheckStatus.REJECTED_REPLAY_DUPLICATE,
                guard.checkAndRecord("deliv-77", now.minusSeconds(10)).status());
        assertEquals(ReplayCheckStatus.REJECTED_TIMESTAMP_TOO_OLD,
                guard.checkAndRecord("deliv-78", now.minusSeconds(400)).status());
    }

    @Test
    void graphQlQueryDosGuardThroughFacade() {
        GraphQlGuardPolicy policy = HttpProtocolKit.graphQlGuardPolicyBuilder()
                .maxDepth(3)
                .maxAliases(2)
                .build();

        GraphQlGuardDecision ok = HttpProtocolKit.evaluateGraphQlQuery("{ user { id name } }", policy);
        assertTrue(ok.allowed());
        assertEquals(2, ok.metrics().maxDepth());

        GraphQlGuardDecision blocked = HttpProtocolKit.evaluateGraphQlQuery(
                "{ a: user { b: posts { c: comments { id } } } }", policy
        );
        assertFalse(blocked.allowed());
        assertTrue(blocked.violations().stream().anyMatch(v -> v.startsWith("MAX_DEPTH_EXCEEDED")));
        assertTrue(blocked.violations().stream().anyMatch(v -> v.startsWith("MAX_ALIASES_EXCEEDED")));
    }

    @Test
    void endToEndApiGatewayProtectionPipelineBatch3() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);

        // 1. Guard GraphQL query before execution
        GraphQlGuardDecision gql = HttpProtocolKit.evaluateGraphQlQuery("query { viewer { id email } }");
        assertTrue(gql.allowed());

        // 2. Verify webhook replay freshness
        WebhookReplayWindowGuard replayGuard = HttpProtocolKit.newWebhookReplayGuard(Duration.ofMinutes(5), clock);
        assertTrue(replayGuard.isFreshAndRecord("wh-evt-99", clock.instant().minusSeconds(12)));

        // 3. Emit IETF RateLimit + RFC 9110 Retry-After on quota exhaustion
        RateLimitHeaders quota = HttpProtocolKit.rateLimitHeadersBuilder()
                .limit(100)
                .remaining(0)
                .resetSeconds(45)
                .addPolicy(100, 60)
                .build();
        assertTrue(quota.isExhausted());
        RetryAfterHeader retryAfter = HttpProtocolKit.retryAfterSeconds(quota.resetSeconds());
        assertEquals("45", retryAfter.toHeaderValue());

        // 4. Attach RFC 8594 Sunset & Deprecation headers on legacy v1 route
        Map<String, String> lifecycleHeaders = HttpProtocolKit.apiLifecycleBuilder()
                .deprecatedNow()
                .sunsetAt(Instant.parse("2026-07-15T12:00:00Z"))
                .sunsetLink("https://docs.example.com/v2")
                .build()
                .toHttpHeaders();
        assertEquals(OptionalLong.of(30L), HttpProtocolKit.parseApiLifecycle(lifecycleHeaders).daysUntilSunset(clock));
    }

    @Test
    void batch4HttpSkillsThroughFacade() {
        String rpc = HttpProtocolKit.encodeJsonRpc2Request("1", "ping", "[]");
        assertEquals("ping", HttpProtocolKit.parseJsonRpc2Request(rpc).method());

        String nd = HttpProtocolKit.writeNdjson(List.of("{\"a\":1}", "{\"a\":2}"));
        assertEquals(2, HttpProtocolKit.readNdjson(nd).size());

        String hal = HttpProtocolKit.halDocument().property("id", 1).self("/items/1").toJson();
        assertTrue(hal.contains("\"_links\""));

        String jsonApi = HttpProtocolKit.formatJsonApiSingle(
                com.msp.http.jsonapi.JsonApiFormatter.ResourceObject.of("items", "1", Map.of("name", "Pen")),
                Map.of("v", 1));
        assertTrue(jsonApi.contains("\"jsonapi\":{\"version\":\"1.1\"}"));

        assertTrue(HttpProtocolKit.matchesODataFilter("price ge 100 and startswith(name, 'Pro')",
                Map.of("price", 150, "name", "ProMax")));
    }

    @Test
    void batch5HttpSkillsThroughFacade() {
        assertTrue(HttpProtocolKit.matchesRsqlQuery("status==OK;amount=ge=10",
                Map.of("status", "OK", "amount", 25)));
        assertEquals("/users/42?lang=ko", HttpProtocolKit.expandUriTemplate(
                "/users/{id}{?lang}", Map.of("id", 42, "lang", "ko")));

        String form = HttpProtocolKit.encodeFormUrlEncoded(Map.of("q", List.of("a b")));
        assertEquals(List.of("a b"), HttpProtocolKit.decodeFormUrlEncoded(form).get("q"));

        byte[] rangeBody = HttpProtocolKit.encodeMultipartByteRanges("b1", List.of(
                new com.msp.http.byteranges.MultipartByteRangesCodec.ByteRangePart(0, 1, 10, "text/plain", "hi".getBytes())));
        assertEquals(1, com.msp.http.byteranges.MultipartByteRangesCodec.decode("b1", rangeBody).size());

        byte[] chunked = HttpProtocolKit.encodeChunkedTransfer("hello".getBytes(), 2, Map.of("X-T", "1"));
        var decoded = HttpProtocolKit.decodeChunkedTransfer(chunked);
        assertEquals("hello", new String(decoded.payload()));
        assertEquals("1", decoded.trailers().get("X-T"));
    }

    @Test
    void batch6HttpSkillsThroughFacade() {
        var wsFrame = new com.msp.http.wsframe.WebSocketFrameCodec.WebSocketFrame(
                true, com.msp.http.wsframe.WebSocketFrameCodec.OPCODE_TEXT, false, null, "hi".getBytes());
        assertEquals("hi", HttpProtocolKit.decodeWebSocketFrame(HttpProtocolKit.encodeWebSocketFrame(wsFrame)).payloadAsUtf8());

        assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", HttpProtocolKit.computeWebSocketAccept("dGhlIHNhbXBsZSBub25jZQ=="));

        var csp = HttpProtocolKit.newCspPolicyBuilder().defaultSrc("'self'").objectSrc("'none'");
        assertTrue(csp.audit().isEmpty());

        var hsts = HttpProtocolKit.recommendedHstsPreload();
        assertTrue(hsts.isPreloadEligible());

        String perms = HttpProtocolKit.newPermissionsPolicyBuilder().deny("camera").allowSelf("microphone").build();
        assertEquals("camera=(), microphone=(self)", perms);
    }

    @Test
    void batch7HttpSkillsThroughFacade() {
        assertEquals(Optional.of("https://a.com/"),
                HttpProtocolKit.evaluateReferrerPolicy(
                        com.msp.http.referrer.ReferrerPolicyEvaluator.Policy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN,
                        "https://a.com/secret", "https://b.com/dest"));

        var baggage = HttpProtocolKit.parseW3cBaggage("tenant=acme;tier=pro");
        assertEquals("acme", baggage.get("tenant").value());
        assertEquals("tenant=acme;tier=pro", HttpProtocolKit.serializeW3cBaggage(baggage));

        String timing = HttpProtocolKit.newServerTimingBuilder().add("db", 12.5, "SQL").build();
        assertEquals("db;dur=12.50;desc=\"SQL\"", timing);

        String hints = HttpProtocolKit.newEarlyHintsLinkBuilder().preload("/app.css", "style").buildCombinedHeader();
        assertEquals("</app.css>; rel=preload; as=style", hints);

        var robots = HttpProtocolKit.parseRobotsTxt("User-agent: *\nDisallow: /private/\nAllow: /private/ok\n");
        assertFalse(robots.isAllowed("Bot", "/private/x"));
        assertTrue(robots.isAllowed("Bot", "/private/ok"));
    }

    @Test
    void batch8HttpSkillsThroughFacade() {
        String sitemap = HttpProtocolKit.buildSitemapXml(List.of(
                new com.msp.http.sitemap.SitemapXmlStreamBuilder.UrlEntry("https://example.com/", "2026-12-23", "daily", 1.0)));
        assertTrue(sitemap.contains("<loc>https://example.com/</loc>"));

        String rss = com.msp.http.feed.RssAtomFeedParser.buildRss2("Blog", "https://example.com", "Desc", List.of());
        assertEquals("Blog", HttpProtocolKit.parseRssOrAtomFeed(rss).title());

        var og = HttpProtocolKit.extractOpenGraphMeta("<meta property=\"og:title\" content=\"Hi\"/>");
        assertEquals("Hi", og.openGraph().get("og:title"));

        var router = HttpProtocolKit.newStandardApiVersionRouter("v1", java.util.Set.of("v1", "v2"));
        assertEquals("v2", router.resolve(new com.msp.http.apiversion.ApiVersionHeaderRouter.RequestContext(
                "/v2/items", Map.of(), Map.of())).version());

        var ant = HttpProtocolKit.newAntPathMatcher("/api/{ver}/**");
        assertTrue(ant.matches("/api/v2/orders/1"));
        assertEquals("v2", ant.extractVariables("/api/v2/orders/1").get("ver"));
    }

    @Test
    void batch9HttpSkillsThroughFacade() throws Exception {
        assertTrue(HttpProtocolKit.newHostHeaderGuard(java.util.Set.of("*.example.com")).isAllowed("api.example.com:443"));
        var pub = java.net.InetAddress.getByAddress("a.com", new byte[]{93, (byte) 184, (byte) 216, 34});
        assertTrue(HttpProtocolKit.newSsrfUrlValidator(h -> List.of(pub)).validate("https://a.com/ok").safe());
        assertTrue(HttpProtocolKit.newProxyBypassEvaluator(".internal,10.0.0.0/8").shouldBypass("10.1.2.3", 80));
        assertTrue(HttpProtocolKit.newHttpRetryPolicy(3, Duration.ofMillis(50), Duration.ofSeconds(1))
                .decide("GET", 503, 1, false, null).shouldRetry());
        assertEquals("OK", HttpProtocolKit.lookupHttpStatus(200).orElseThrow().reasonPhrase());
    }

    @Test
    void batch10HttpSkillsThroughFacade() {
        assertEquals("application/json",
                HttpProtocolKit.negotiateMediaType("application/json;q=0.9", List.of("text/plain", "application/json")).orElseThrow().toString());
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        assertEquals(t, HttpProtocolKit.parseHttpDate(HttpProtocolKit.formatImfFixdate(t)));
        assertEquals("Basic", HttpProtocolKit.parseWwwAuthenticate("Basic realm=\"app\"").get(0).scheme());
        assertTrue(HttpProtocolKit.parseClientHints(Map.of("Sec-CH-UA-Mobile", "?1")).mobile());
        assertEquals(64, HttpProtocolKit.fingerprintHttpRequest("GET", "/a", Map.of(), Map.of(), java.util.Set.of()).length());
    }
}
