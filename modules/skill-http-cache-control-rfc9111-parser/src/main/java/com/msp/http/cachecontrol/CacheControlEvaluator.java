package com.msp.http.cachecontrol;

import com.msp.http.cachecontrol.CacheFreshnessResult.Cacheability;
import com.msp.http.cachecontrol.CacheFreshnessResult.FreshnessStatus;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * RFC 9111 Cache-Control freshness lifetime and staleness evaluator for shared (CDN/proxy) and private (browser) caches.
 */
public final class CacheControlEvaluator {

    private CacheControlEvaluator() {
    }

    /**
     * Evaluates a response {@link CacheControl} given its current age in seconds.
     *
     * @param responseCc        parsed response Cache-Control directives
     * @param currentAgeSeconds non-negative current age of the stored response in seconds
     * @param sharedCache       true for shared caches (CDN/API Gateway), false for private caches (browser)
     * @return evaluation result
     */
    public static CacheFreshnessResult evaluateResponse(
            CacheControl responseCc,
            long currentAgeSeconds,
            boolean sharedCache
    ) {
        Objects.requireNonNull(responseCc, "responseCc");
        if (currentAgeSeconds < 0) {
            throw new IllegalArgumentException("currentAgeSeconds must be >= 0, got: " + currentAgeSeconds);
        }

        if (responseCc.isNoStore()) {
            return new CacheFreshnessResult(
                    Cacheability.NO_STORE,
                    FreshnessStatus.NOT_CACHEABLE,
                    0,
                    currentAgeSeconds,
                    0,
                    true
            );
        }

        if (sharedCache && responseCc.isPrivate() && responseCc.privateFields().isEmpty()) {
            return new CacheFreshnessResult(
                    Cacheability.PRIVATE_ONLY,
                    FreshnessStatus.NOT_CACHEABLE,
                    0,
                    currentAgeSeconds,
                    0,
                    true
            );
        }

        long lifetime = computeFreshnessLifetime(responseCc, sharedCache);

        if (responseCc.isNoCache() && responseCc.noCacheFields().isEmpty()) {
            return new CacheFreshnessResult(
                    Cacheability.STORABLE,
                    FreshnessStatus.MUST_REVALIDATE,
                    lifetime,
                    currentAgeSeconds,
                    0,
                    true
            );
        }

        if (currentAgeSeconds < lifetime) {
            return new CacheFreshnessResult(
                    Cacheability.STORABLE,
                    FreshnessStatus.FRESH,
                    lifetime,
                    currentAgeSeconds,
                    lifetime - currentAgeSeconds,
                    false
            );
        }

        long staleDuration = currentAgeSeconds - lifetime;
        boolean strictRevalidate = responseCc.isMustRevalidate()
                || (sharedCache && responseCc.isProxyRevalidate());
        if (strictRevalidate) {
            return new CacheFreshnessResult(
                    Cacheability.STORABLE,
                    FreshnessStatus.MUST_REVALIDATE,
                    lifetime,
                    currentAgeSeconds,
                    0,
                    true
            );
        }

        if (responseCc.staleWhileRevalidate().isPresent()
                && staleDuration < responseCc.staleWhileRevalidate().getAsLong()) {
            return new CacheFreshnessResult(
                    Cacheability.STORABLE,
                    FreshnessStatus.STALE_WHILE_REVALIDATE,
                    lifetime,
                    currentAgeSeconds,
                    0,
                    true
            );
        }

        return new CacheFreshnessResult(
                Cacheability.STORABLE,
                FreshnessStatus.STALE,
                lifetime,
                currentAgeSeconds,
                0,
                true
        );
    }

    /**
     * Evaluates a response using its generation timestamp and current clock instant.
     */
    public static CacheFreshnessResult evaluateResponse(
            CacheControl responseCc,
            Instant responseTime,
            Instant now,
            boolean sharedCache
    ) {
        Objects.requireNonNull(responseTime, "responseTime");
        Objects.requireNonNull(now, "now");
        long ageSeconds = Math.max(0L, Duration.between(responseTime, now).toSeconds());
        return evaluateResponse(responseCc, ageSeconds, sharedCache);
    }

    /**
     * Computes freshness lifetime per RFC 9111 §4.2.1:
     * s-maxage takes precedence over max-age for shared caches.
     */
    public static long computeFreshnessLifetime(CacheControl responseCc, boolean sharedCache) {
        Objects.requireNonNull(responseCc, "responseCc");
        if (sharedCache && responseCc.sMaxAge().isPresent()) {
            return responseCc.sMaxAge().getAsLong();
        }
        if (responseCc.maxAge().isPresent()) {
            return responseCc.maxAge().getAsLong();
        }
        return 0L;
    }
}
