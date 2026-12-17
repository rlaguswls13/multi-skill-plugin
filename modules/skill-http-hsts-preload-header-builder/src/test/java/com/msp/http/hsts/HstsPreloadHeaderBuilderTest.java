package com.msp.http.hsts;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HstsPreloadHeaderBuilderTest {

    @Test
    void buildsRecommendedPreloadHeader() {
        var hsts = HstsPreloadHeaderBuilder.recommendedPreload();
        assertEquals("max-age=63072000; includeSubDomains; preload", hsts.toHeaderValue());
        assertTrue(hsts.isPreloadEligible());
        assertTrue(hsts.preloadViolations().isEmpty());
    }

    @Test
    void parsesHeaderAndReportsPreloadViolations() {
        var parsed = HstsPreloadHeaderBuilder.parse("max-age=86400; preload");
        assertEquals(86400L, parsed.maxAgeSeconds());
        assertFalse(parsed.includeSubDomains());
        assertTrue(parsed.preload());
        assertFalse(parsed.isPreloadEligible());
        assertEquals(2, parsed.preloadViolations().size());
    }

    @Test
    void rejectsMissingMaxAge() {
        assertThrows(IllegalArgumentException.class,
                () -> HstsPreloadHeaderBuilder.parse("includeSubDomains; preload"));
    }
}
