package com.msp.starter.httpproto;

import com.msp.http.acceptenc.AcceptEncodingNegotiator;
import com.msp.http.acceptenc.EncodingNegotiationResult;
import com.msp.http.acceptenc.EncodingPreference;
import com.msp.http.acceptlang.AcceptLanguageNegotiator;
import com.msp.http.acceptlang.AcceptLanguageParser;
import com.msp.http.acceptlang.LanguageRange;
import com.msp.http.acceptlang.NegotiationResult;
import com.msp.http.cachecontrol.CacheControl;
import com.msp.http.cachecontrol.CacheControlEvaluator;
import com.msp.http.cachecontrol.CacheFreshnessResult;
import com.msp.http.contentdisp.ContentDisposition;
import com.msp.http.contentrange.ContentRange;
import com.msp.http.graphqlguard.GraphQlGuardDecision;
import com.msp.http.graphqlguard.GraphQlGuardPolicy;
import com.msp.http.graphqlguard.GraphQlQueryAnalyzer;
import com.msp.http.graphqlguard.GraphQlQueryMetrics;
import com.msp.http.idempotency.IdempotencyKeyManager;
import com.msp.http.prefer.PreferHeader;
import com.msp.http.prefer.PreferenceAppliedHeader;
import com.msp.http.ratelimitheader.RateLimitHeaders;
import com.msp.http.ratelimitheader.RateLimitPolicy;
import com.msp.http.retryafter.RetryAfterHeader;
import com.msp.http.sunset.ApiLifecycleHeaders;
import com.msp.http.traceparent.TraceContext;
import com.msp.http.traceparent.TraceParent;
import com.msp.http.traceparent.TraceState;
import com.msp.http.varykey.CacheKeyResult;
import com.msp.http.varykey.VaryCacheKeyBuilder;
import com.msp.http.varykey.VaryHeader;
import com.msp.http.webhookreplay.WebhookReplayWindowGuard;
import com.msp.http.webhooksig.WebhookSignatureVerifier;
import com.msp.http.webhooksig.WebhookVerificationResult;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Unified zero-dependency facade for {@code starter-http-protocol} (Group G02: HTTP &amp; Web Protocol).
 * Aggregates RFC 9111 Cache-Control, RFC 9110 Accept-Language, IETF Idempotency-Key,
 * Multi-Provider Webhook HMAC-SHA256 Verification, and W3C Trace Context propagation.
 */
public final class HttpProtocolKit {

    private static final WebhookSignatureVerifier DEFAULT_WEBHOOK_VERIFIER = new WebhookSignatureVerifier();

    private HttpProtocolKit() {
    }

    // ==================== 1. RFC 9111 Cache-Control ====================

    public static CacheControl parseCacheControl(String header) {
        return CacheControl.parse(header);
    }

    public static CacheControl.Builder cacheControlBuilder() {
        return CacheControl.builder();
    }

    public static CacheFreshnessResult evaluateCacheFreshness(
            String cacheControlHeader,
            long currentAgeSeconds,
            boolean sharedCache
    ) {
        return CacheControlEvaluator.evaluateResponse(
                CacheControl.parse(cacheControlHeader),
                currentAgeSeconds,
                sharedCache
        );
    }

    // ==================== 2. RFC 9110 Accept-Language ====================

    public static List<LanguageRange> parseAcceptLanguage(String header) {
        return AcceptLanguageParser.parse(header);
    }

    public static NegotiationResult negotiateLanguage(
            String acceptLanguageHeader,
            List<String> supportedLocales,
            String defaultLocale
    ) {
        return AcceptLanguageNegotiator.negotiate(acceptLanguageHeader, supportedLocales, defaultLocale);
    }

    public static String negotiateBestLocale(
            String acceptLanguageHeader,
            List<String> supportedLocales,
            String defaultLocale
    ) {
        return AcceptLanguageNegotiator.negotiateBestLocale(acceptLanguageHeader, supportedLocales, defaultLocale);
    }

    // ==================== 3. IETF Idempotency-Key ====================

    public static IdempotencyKeyManager newIdempotencyManager(Duration ttl) {
        return new IdempotencyKeyManager(ttl);
    }

    public static IdempotencyKeyManager newIdempotencyManager(Duration ttl, Clock clock) {
        return new IdempotencyKeyManager(ttl, clock);
    }

    public static String idempotencyFingerprint(String method, String path, String body) {
        return IdempotencyKeyManager.computeFingerprint(method, path, body);
    }

    // ==================== 4. Webhook Signature (GitHub / Stripe / Slack) ====================

    public static WebhookSignatureVerifier newWebhookVerifier(Clock clock) {
        return new WebhookSignatureVerifier(clock);
    }

    public static String signGitHubWebhook(String secret, String payload) {
        return DEFAULT_WEBHOOK_VERIFIER.signGitHub(secret, payload);
    }

    public static WebhookVerificationResult verifyGitHubWebhook(
            String secret,
            String payload,
            String signatureHeader
    ) {
        return DEFAULT_WEBHOOK_VERIFIER.verifyGitHub(secret, payload, signatureHeader);
    }

    public static String signStripeWebhook(String secret, long timestampEpochSeconds, String payload) {
        return DEFAULT_WEBHOOK_VERIFIER.signStripe(secret, timestampEpochSeconds, payload);
    }

    public static WebhookVerificationResult verifyStripeWebhook(
            String secret,
            String payload,
            String stripeSignatureHeader,
            Duration tolerance
    ) {
        return DEFAULT_WEBHOOK_VERIFIER.verifyStripe(secret, payload, stripeSignatureHeader, tolerance);
    }

    public static String signSlackWebhook(String secret, long timestampEpochSeconds, String payload) {
        return DEFAULT_WEBHOOK_VERIFIER.signSlack(secret, timestampEpochSeconds, payload);
    }

    public static WebhookVerificationResult verifySlackWebhook(
            String secret,
            String timestampHeader,
            String payload,
            String slackSignatureHeader,
            Duration tolerance
    ) {
        return DEFAULT_WEBHOOK_VERIFIER.verifySlack(secret, timestampHeader, payload, slackSignatureHeader, tolerance);
    }

    // ==================== 5. W3C Trace Context ====================

    public static TraceParent parseTraceParent(String traceParentHeader) {
        return TraceParent.parse(traceParentHeader);
    }

    public static TraceParent generateTraceParent(boolean sampled) {
        return TraceParent.generate(sampled);
    }

    public static TraceParent deriveChildTraceParent(String traceParentHeader) {
        return TraceParent.parse(traceParentHeader).createChild();
    }

    public static TraceState parseTraceState(String traceStateHeader) {
        return TraceState.parse(traceStateHeader);
    }

    public static TraceContext parseTraceContext(String traceParentHeader, String traceStateHeader) {
        return TraceContext.parse(traceParentHeader, traceStateHeader);
    }

    // ==================== 6. RFC 9110 Accept-Encoding ====================

    public static List<EncodingPreference> parseAcceptEncoding(String acceptEncodingHeader) {
        return AcceptEncodingNegotiator.parse(acceptEncodingHeader);
    }

    public static EncodingNegotiationResult negotiateEncoding(
            String acceptEncodingHeader,
            List<String> serverSupportedEncodings
    ) {
        return AcceptEncodingNegotiator.negotiate(acceptEncodingHeader, serverSupportedEncodings);
    }

    public static Optional<String> negotiateBestEncoding(
            String acceptEncodingHeader,
            List<String> serverSupportedEncodings
    ) {
        return AcceptEncodingNegotiator.negotiateBest(acceptEncodingHeader, serverSupportedEncodings);
    }

    // ==================== 7. RFC 9110 Vary Cache Key ====================

    public static VaryHeader parseVary(String varyHeader) {
        return VaryHeader.parse(varyHeader);
    }

    public static CacheKeyResult buildVaryCacheKey(
            String method,
            String normalizedUri,
            String varyHeader,
            Map<String, String> requestHeaders
    ) {
        return VaryCacheKeyBuilder.buildFromSingleValues(method, normalizedUri, varyHeader, requestHeaders);
    }

    public static CacheKeyResult buildVaryCacheKeyMulti(
            String method,
            String normalizedUri,
            VaryHeader vary,
            Map<String, List<String>> requestHeaders
    ) {
        return VaryCacheKeyBuilder.build(method, normalizedUri, vary, requestHeaders);
    }

    // ==================== 8. RFC 6266 / RFC 5987 Content-Disposition ====================

    public static ContentDisposition attachmentDisposition(String filename) {
        return ContentDisposition.attachment(filename);
    }

    public static ContentDisposition inlineDisposition(String filename) {
        return ContentDisposition.inline(filename);
    }

    public static ContentDisposition parseContentDisposition(String headerValue) {
        return ContentDisposition.parse(headerValue);
    }

    // ==================== 9. RFC 9110 Content-Range ====================

    public static ContentRange parseContentRange(String headerValue) {
        return ContentRange.parse(headerValue);
    }

    public static ContentRange contentRangeBytes(long firstPos, long lastPos, long completeLength) {
        return ContentRange.bytes(firstPos, lastPos, completeLength);
    }

    public static ContentRange evaluateByteRange(long requestedStart, long requestedEnd, long totalLength) {
        return ContentRange.forByteRangeRequest(requestedStart, requestedEnd, totalLength);
    }

    // ==================== 10. RFC 7240 Prefer & Preference-Applied ====================

    public static PreferHeader parsePrefer(String preferHeader) {
        return PreferHeader.parse(preferHeader);
    }

    public static PreferHeader.Builder preferBuilder() {
        return PreferHeader.builder();
    }

    public static PreferenceAppliedHeader buildPreferenceApplied(
            String preferHeader,
            Collection<String> appliedPreferenceNames
    ) {
        return PreferHeader.parse(preferHeader).toPreferenceApplied(appliedPreferenceNames);
    }

    public static PreferenceAppliedHeader parsePreferenceApplied(String headerValue) {
        return PreferenceAppliedHeader.parse(headerValue);
    }

    // ==================== 11. RFC 9110 Retry-After ====================

    public static RetryAfterHeader parseRetryAfter(String headerValue) {
        return RetryAfterHeader.parse(headerValue);
    }

    public static RetryAfterHeader retryAfterSeconds(long delaySeconds) {
        return RetryAfterHeader.ofDelaySeconds(delaySeconds);
    }

    public static RetryAfterHeader retryAfterHttpDate(Instant retryAt) {
        return RetryAfterHeader.ofHttpDate(retryAt);
    }

    public static Duration computeRetryAfterWait(String headerValue, Clock clock, Duration maxWait) {
        return RetryAfterHeader.parse(headerValue).computeWaitDuration(clock, maxWait);
    }

    // ==================== 12. RFC 8594 Sunset & Deprecation ====================

    public static ApiLifecycleHeaders.Builder apiLifecycleBuilder() {
        return ApiLifecycleHeaders.builder();
    }

    public static ApiLifecycleHeaders parseApiLifecycle(Map<String, String> headers) {
        return ApiLifecycleHeaders.parse(headers);
    }

    public static String formatSunsetLink(String migrationDocsUrl) {
        return ApiLifecycleHeaders.formatSunsetLink(migrationDocsUrl);
    }

    // ==================== 13. IETF RateLimit & Legacy X-RateLimit-* ====================

    public static RateLimitHeaders.Builder rateLimitHeadersBuilder() {
        return RateLimitHeaders.builder();
    }

    public static RateLimitHeaders parseRateLimitHeaders(Map<String, String> headers) {
        return RateLimitHeaders.parse(headers);
    }

    public static List<RateLimitPolicy> parseRateLimitPolicy(String policyHeader) {
        return RateLimitPolicy.parseAll(policyHeader);
    }

    // ==================== 14. Webhook Replay Window Guard ====================

    public static WebhookReplayWindowGuard newWebhookReplayGuard(Duration tolerance, Clock clock) {
        return new WebhookReplayWindowGuard(tolerance, clock);
    }

    public static WebhookReplayWindowGuard newWebhookReplayGuard(
            Duration tolerance,
            Duration cacheTtl,
            int maxEntries,
            Clock clock
    ) {
        return new WebhookReplayWindowGuard(tolerance, cacheTtl, maxEntries, clock);
    }

    // ==================== 15. GraphQL Query Lite Guard ====================

    public static GraphQlQueryMetrics analyzeGraphQlQuery(String query) {
        return GraphQlQueryAnalyzer.analyze(query);
    }

    public static GraphQlGuardDecision evaluateGraphQlQuery(String query) {
        return GraphQlQueryAnalyzer.evaluate(query);
    }

    public static GraphQlGuardDecision evaluateGraphQlQuery(String query, GraphQlGuardPolicy policy) {
        return GraphQlQueryAnalyzer.evaluate(query, policy);
    }

    public static GraphQlGuardPolicy.Builder graphQlGuardPolicyBuilder() {
        return GraphQlGuardPolicy.builder();
    }

    // ==================== 16. JSON-RPC 2.0 Envelope Codec (Batch 4) ====================

    public static String encodeJsonRpc2Request(String id, String method, String paramsJson) {
        return com.msp.http.jsonrpc2.JsonRpc2Codec.encodeRequest(
                new com.msp.http.jsonrpc2.JsonRpc2Codec.RpcRequest(id, method, paramsJson));
    }

    public static com.msp.http.jsonrpc2.JsonRpc2Codec.RpcRequest parseJsonRpc2Request(String json) {
        return com.msp.http.jsonrpc2.JsonRpc2Codec.parseRequest(json);
    }

    // ==================== 17. NDJSON Stream Codec (Batch 4) ====================

    public static String writeNdjson(Iterable<String> jsonItems) {
        return com.msp.http.ndjson.NdjsonStreamCodec.writeToString(jsonItems);
    }

    public static List<String> readNdjson(String ndjson) {
        return com.msp.http.ndjson.NdjsonStreamCodec.readAll(ndjson);
    }

    // ==================== 18. HAL HATEOAS Document Builder (Batch 4) ====================

    public static com.msp.http.hal.HalDocumentBuilder halDocument() {
        return com.msp.http.hal.HalDocumentBuilder.create();
    }

    // ==================== 19. JSON:API 1.1 Document Formatter (Batch 4) ====================

    public static String formatJsonApiSingle(com.msp.http.jsonapi.JsonApiFormatter.ResourceObject resource,
                                             Map<String, Object> meta) {
        return com.msp.http.jsonapi.JsonApiFormatter.formatSingle(resource, meta);
    }

    // ==================== 20. OData $filter Parser (Batch 4) ====================

    public static boolean matchesODataFilter(String filterExpression, Map<String, ?> record) {
        return com.msp.http.odata.ODataFilterParser.matches(filterExpression, record);
    }

    // ==================== 21. RSQL/FIQL Query Parser (Batch 5) ====================

    public static boolean matchesRsqlQuery(String query, Map<String, Object> record) {
        return com.msp.http.rsql.RsqlFiqlQueryParser.evaluate(
                com.msp.http.rsql.RsqlFiqlQueryParser.parse(query), record);
    }

    // ==================== 22. RFC 6570 URI Template Expander (Batch 5) ====================

    public static String expandUriTemplate(String template, Map<String, Object> variables) {
        return com.msp.http.uritemplate.UriTemplateExpander.expand(template, variables);
    }

    // ==================== 23. Strict Form URL-Encoded Codec (Batch 5) ====================

    public static String encodeFormUrlEncoded(Map<String, List<String>> params) {
        return com.msp.http.formcodec.FormUrlEncodedCodec.encode(params);
    }

    public static Map<String, List<String>> decodeFormUrlEncoded(String body) {
        return com.msp.http.formcodec.FormUrlEncodedCodec.decode(body);
    }

    // ==================== 24. Multipart ByteRanges Codec (Batch 5) ====================

    public static byte[] encodeMultipartByteRanges(
            String boundary, List<com.msp.http.byteranges.MultipartByteRangesCodec.ByteRangePart> parts) {
        return com.msp.http.byteranges.MultipartByteRangesCodec.encode(boundary, parts);
    }

    // ==================== 25. HTTP/1.1 Chunked Transfer Codec (Batch 5) ====================

    public static byte[] encodeChunkedTransfer(byte[] data, int maxChunkSize, Map<String, String> trailers) {
        return com.msp.http.chunked.ChunkedTransferCodec.encode(data, maxChunkSize, trailers);
    }

    public static com.msp.http.chunked.ChunkedTransferCodec.DecodedBody decodeChunkedTransfer(byte[] chunked) {
        return com.msp.http.chunked.ChunkedTransferCodec.decode(chunked);
    }

    // ==================== 26. WebSocket RFC 6455 Frame Codec (Batch 6) ====================

    public static byte[] encodeWebSocketFrame(com.msp.http.wsframe.WebSocketFrameCodec.WebSocketFrame frame) {
        return com.msp.http.wsframe.WebSocketFrameCodec.encode(frame);
    }

    public static com.msp.http.wsframe.WebSocketFrameCodec.WebSocketFrame decodeWebSocketFrame(byte[] raw) {
        return com.msp.http.wsframe.WebSocketFrameCodec.decode(raw);
    }

    // ==================== 27. WebSocket Handshake Key (Batch 6) ====================

    public static String computeWebSocketAccept(String clientKey) {
        return com.msp.http.wshandshake.WebSocketHandshakeKey.computeAcceptHeader(clientKey);
    }

    // ==================== 28. CSP Policy Builder & Auditor (Batch 6) ====================

    public static com.msp.http.csp.CspPolicyBuilder newCspPolicyBuilder() {
        return new com.msp.http.csp.CspPolicyBuilder();
    }

    // ==================== 29. HSTS Preload Header Builder (Batch 6) ====================

    public static com.msp.http.hsts.HstsPreloadHeaderBuilder.HstsHeader recommendedHstsPreload() {
        return com.msp.http.hsts.HstsPreloadHeaderBuilder.recommendedPreload();
    }

    // ==================== 30. Permissions-Policy Header Builder (Batch 6) ====================

    public static com.msp.http.permspolicy.PermissionsPolicyBuilder newPermissionsPolicyBuilder() {
        return new com.msp.http.permspolicy.PermissionsPolicyBuilder();
    }

    // ==================== 31. Referrer-Policy Evaluator (Batch 7) ====================

    public static Optional<String> evaluateReferrerPolicy(
            com.msp.http.referrer.ReferrerPolicyEvaluator.Policy policy, String sourceUrl, String targetUrl) {
        return com.msp.http.referrer.ReferrerPolicyEvaluator.evaluate(policy, sourceUrl, targetUrl);
    }

    // ==================== 32. W3C Baggage Header Codec (Batch 7) ====================

    public static Map<String, com.msp.http.baggage.W3cBaggageCodec.BaggageEntry> parseW3cBaggage(String header) {
        return com.msp.http.baggage.W3cBaggageCodec.parse(header);
    }

    public static String serializeW3cBaggage(Map<String, com.msp.http.baggage.W3cBaggageCodec.BaggageEntry> entries) {
        return com.msp.http.baggage.W3cBaggageCodec.serialize(entries);
    }

    // ==================== 33. W3C Server-Timing Header Builder (Batch 7) ====================

    public static com.msp.http.servertiming.ServerTimingHeaderBuilder newServerTimingBuilder() {
        return new com.msp.http.servertiming.ServerTimingHeaderBuilder();
    }

    // ==================== 34. HTTP 103 Early Hints Link Builder (Batch 7) ====================

    public static com.msp.http.earlyhints.EarlyHintsLinkBuilder newEarlyHintsLinkBuilder() {
        return new com.msp.http.earlyhints.EarlyHintsLinkBuilder();
    }

    // ==================== 35. RFC 9309 robots.txt Rule Matcher (Batch 7) ====================

    public static com.msp.http.robots.RobotsTxtRuleMatcher parseRobotsTxt(String robotsTxt) {
        return com.msp.http.robots.RobotsTxtRuleMatcher.parse(robotsTxt);
    }

    // ==================== 36–40. Batch 8 Expansion ====================

    public static String buildSitemapXml(List<com.msp.http.sitemap.SitemapXmlStreamBuilder.UrlEntry> entries) {
        return com.msp.http.sitemap.SitemapXmlStreamBuilder.buildUrlSet(entries);
    }

    public static com.msp.http.feed.RssAtomFeedParser.Feed parseRssOrAtomFeed(String xml) {
        return com.msp.http.feed.RssAtomFeedParser.parse(xml);
    }

    public static com.msp.http.opengraph.OpenGraphMetaExtractor.PageMetadata extractOpenGraphMeta(String html) {
        return com.msp.http.opengraph.OpenGraphMetaExtractor.extract(html);
    }

    public static com.msp.http.apiversion.ApiVersionHeaderRouter newStandardApiVersionRouter(
            String defaultVersion, java.util.Set<String> supportedVersions) {
        return com.msp.http.apiversion.ApiVersionHeaderRouter.standard(defaultVersion, supportedVersions);
    }

    public static com.msp.http.antpath.AntPathPatternMatcher newAntPathMatcher(String pattern) {
        return new com.msp.http.antpath.AntPathPatternMatcher(pattern);
    }

    // ==================== 41–45. Batch 9 Expansion ====================

    public static com.msp.http.hostguard.HostHeaderWhitelistGuard newHostHeaderGuard(java.util.Set<String> allowedHosts) {
        return new com.msp.http.hostguard.HostHeaderWhitelistGuard(allowedHosts);
    }

    public static com.msp.http.ssrfguard.SsrfUrlTargetValidator newSsrfUrlValidator(
            java.util.function.Function<String, List<java.net.InetAddress>> dnsResolver) {
        return new com.msp.http.ssrfguard.SsrfUrlTargetValidator(dnsResolver);
    }

    public static com.msp.http.proxypac.ProxyBypassRuleEvaluator newProxyBypassEvaluator(String noProxyCsv) {
        return new com.msp.http.proxypac.ProxyBypassRuleEvaluator(noProxyCsv);
    }

    public static com.msp.http.retrypolicy.HttpCircuitAwareRetryPolicy newHttpRetryPolicy(
            int maxAttempts, Duration baseDelay, Duration maxDelay) {
        return new com.msp.http.retrypolicy.HttpCircuitAwareRetryPolicy(maxAttempts, baseDelay, maxDelay);
    }

    public static Optional<com.msp.http.statuscat.Rfc9110StatusCodeCatalog.StatusInfo> lookupHttpStatus(int statusCode) {
        return com.msp.http.statuscat.Rfc9110StatusCodeCatalog.lookup(statusCode);
    }

    // ==================== 46–50. Batch 10 Expansion (Final — 50 Modules Complete) ====================

    public static Optional<com.msp.http.mediatype.MediaTypeMatcherParser.MediaType> negotiateMediaType(
            String acceptHeader, List<String> supportedTypes) {
        return com.msp.http.mediatype.MediaTypeMatcherParser.negotiate(acceptHeader, supportedTypes);
    }

    public static String formatImfFixdate(Instant instant) {
        return com.msp.http.httpdate.HttpDateImfFixdateCodec.format(instant);
    }

    public static Instant parseHttpDate(String httpDate) {
        return com.msp.http.httpdate.HttpDateImfFixdateCodec.parse(httpDate);
    }

    public static List<com.msp.http.wwwauth.WwwAuthenticateChallengeCodec.Challenge> parseWwwAuthenticate(String header) {
        return com.msp.http.wwwauth.WwwAuthenticateChallengeCodec.parseHeader(header);
    }

    public static com.msp.http.clienthints.ClientHintsHeaderParser.ClientHints parseClientHints(Map<String, String> headers) {
        return com.msp.http.clienthints.ClientHintsHeaderParser.parseHeaders(headers);
    }

    public static String fingerprintHttpRequest(
            String method, String path, Map<String, String> queryParams,
            Map<String, String> headers, java.util.Set<String> includedHeaders) {
        return com.msp.http.reqfp.HttpRequestFingerprinter.fingerprintSha256(
                method, path, queryParams, headers, includedHeaders);
    }
}
