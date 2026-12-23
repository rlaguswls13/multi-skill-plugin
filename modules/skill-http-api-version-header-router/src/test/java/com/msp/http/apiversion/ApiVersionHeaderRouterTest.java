package com.msp.http.apiversion;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ApiVersionHeaderRouterTest {

    private final ApiVersionHeaderRouter router =
            ApiVersionHeaderRouter.standard("v1", Set.of("v1", "v2"));

    @Test
    void resolvesByPrecedencePathOverHeaderOverMediaType() {
        var fromPath = router.resolve(new ApiVersionHeaderRouter.RequestContext(
                "/v2/orders", Map.of("X-API-Version", "v1"), Map.of()));
        assertEquals("v2", fromPath.version());
        assertEquals(ApiVersionHeaderRouter.Source.PATH, fromPath.source());
        assertTrue(fromPath.supported());

        var fromHeader = router.resolve(new ApiVersionHeaderRouter.RequestContext(
                "/orders", Map.of("x-api-version", "2"), Map.of()));
        assertEquals("v2", fromHeader.version());
        assertEquals(ApiVersionHeaderRouter.Source.HEADER, fromHeader.source());
    }

    @Test
    void resolvesVendorMediaTypeAndMarksUnsupportedVersion() {
        var fromAccept = router.resolve(new ApiVersionHeaderRouter.RequestContext(
                "/orders", Map.of("Accept", "application/vnd.acme.v3+json"), Map.of()));
        assertEquals("v3", fromAccept.version());
        assertEquals(ApiVersionHeaderRouter.Source.MEDIA_TYPE, fromAccept.source());
        assertFalse(fromAccept.supported());
    }

    @Test
    void fallsBackToDefaultVersion() {
        var res = router.resolve(new ApiVersionHeaderRouter.RequestContext("/health", Map.of(), Map.of()));
        assertEquals("v1", res.version());
        assertEquals(ApiVersionHeaderRouter.Source.DEFAULT, res.source());
        assertTrue(res.supported());
    }
}
