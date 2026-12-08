package com.msp.starter.httpproto;

import com.msp.http.acceptlang.AcceptLanguageNegotiator;
import com.msp.http.acceptlang.AcceptLanguageParser;
import com.msp.http.acceptlang.LanguageRange;
import com.msp.http.acceptlang.NegotiationResult;
import com.msp.http.cachecontrol.CacheControl;
import com.msp.http.cachecontrol.CacheControlEvaluator;
import com.msp.http.cachecontrol.CacheFreshnessResult;
import com.msp.http.idempotency.IdempotencyKeyManager;
import com.msp.http.traceparent.TraceContext;
import com.msp.http.traceparent.TraceParent;
import com.msp.http.traceparent.TraceState;
import com.msp.http.webhooksig.WebhookSignatureVerifier;
import com.msp.http.webhooksig.WebhookVerificationResult;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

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
}
