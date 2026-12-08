package com.msp.http.cachecontrol;

import com.msp.http.cachecontrol.CacheFreshnessResult.Cacheability;
import com.msp.http.cachecontrol.CacheFreshnessResult.FreshnessStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CacheControlTest {

    @Test
    void parseStandardResponseDirectives() {
        CacheControl cc = CacheControl.parse(
                "public, max-age=300, s-maxage=600, stale-while-revalidate=60, must-revalidate");

        assertTrue(cc.isPublic());
        assertEquals(300L, cc.maxAge().orElseThrow());
        assertEquals(600L, cc.sMaxAge().orElseThrow());
        assertEquals(60L, cc.staleWhileRevalidate().orElseThrow());
        assertTrue(cc.isMustRevalidate());
        assertFalse(cc.isNoStore());
    }

    @Test
    void parseQuotedFieldNamesWithCommas() {
        CacheControl cc = CacheControl.parse(
                "no-cache=\"Set-Cookie, Authorization\", private=\"X-User-Token\", max-age=120");

        assertTrue(cc.isNoCache());
        assertEquals(List.of("Set-Cookie", "Authorization"), cc.noCacheFields());
        assertTrue(cc.isPrivate());
        assertEquals(List.of("X-User-Token"), cc.privateFields());
        assertEquals(120L, cc.maxAge().orElseThrow());
    }

    @Test
    void builderAndHeaderRoundTrip() {
        CacheControl built = CacheControl.builder()
                .isPublic(true)
                .maxAge(3600)
                .sMaxAge(86400)
                .staleWhileRevalidate(120)
                .immutable(true)
                .build();

        String header = built.toHeaderValue();
        assertEquals("public, max-age=3600, s-maxage=86400, stale-while-revalidate=120, immutable", header);
        assertEquals(built, CacheControl.parse(header));
    }

    @Test
    void sharedCachePrefersSMaxAgeOverMaxAge() {
        CacheControl cc = CacheControl.parse("public, max-age=60, s-maxage=300");

        CacheFreshnessResult shared = CacheControlEvaluator.evaluateResponse(cc, 120, true);
        assertTrue(shared.isFresh());
        assertEquals(300L, shared.freshnessLifetimeSeconds());
        assertEquals(180L, shared.remainingFreshSeconds());

        CacheFreshnessResult priv = CacheControlEvaluator.evaluateResponse(cc, 120, false);
        assertEquals(FreshnessStatus.STALE, priv.status());
        assertEquals(60L, priv.freshnessLifetimeSeconds());
        assertTrue(priv.revalidationRequired());
    }

    @Test
    void noStoreAndPrivateOnSharedCacheAreNotCacheable() {
        CacheFreshnessResult noStore = CacheControlEvaluator.evaluateResponse(
                CacheControl.parse("no-store, max-age=600"), 10, false);
        assertEquals(Cacheability.NO_STORE, noStore.cacheability());
        assertEquals(FreshnessStatus.NOT_CACHEABLE, noStore.status());

        CacheFreshnessResult privateOnCdn = CacheControlEvaluator.evaluateResponse(
                CacheControl.parse("private, max-age=600"), 10, true);
        assertEquals(Cacheability.PRIVATE_ONLY, privateOnCdn.cacheability());
        assertEquals(FreshnessStatus.NOT_CACHEABLE, privateOnCdn.status());
    }

    @Test
    void staleWhileRevalidateWindowAndMustRevalidate() {
        CacheControl swrCc = CacheControl.parse("public, max-age=60, stale-while-revalidate=30");
        CacheFreshnessResult withinSwr = CacheControlEvaluator.evaluateResponse(swrCc, 75, true);
        assertEquals(FreshnessStatus.STALE_WHILE_REVALIDATE, withinSwr.status());
        assertTrue(withinSwr.revalidationRequired());

        CacheFreshnessResult pastSwr = CacheControlEvaluator.evaluateResponse(swrCc, 95, true);
        assertEquals(FreshnessStatus.STALE, pastSwr.status());

        CacheControl strictCc = CacheControl.parse("public, max-age=60, must-revalidate");
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        CacheFreshnessResult expiredStrict = CacheControlEvaluator.evaluateResponse(
                strictCc, t0, t0.plusSeconds(70), true);
        assertEquals(FreshnessStatus.MUST_REVALIDATE, expiredStrict.status());
    }

    @Test
    void invalidDeltaSecondsAndBlankHeaderHandling() {
        assertEquals(CacheControl.empty(), CacheControl.parse(null));
        assertEquals(CacheControl.empty(), CacheControl.parse("   "));
        assertThrows(IllegalArgumentException.class, () -> CacheControl.parse("max-age=-10"));
        assertThrows(IllegalArgumentException.class, () -> CacheControl.parse("max-age=abc"));
        assertThrows(IllegalArgumentException.class, () ->
                CacheControlEvaluator.evaluateResponse(CacheControl.empty(), -1, true));
    }
}
