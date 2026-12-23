package com.msp.http.antpath;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AntPathPatternMatcherTest {

    @Test
    void matchesSingleAndDoubleWildcards() {
        assertTrue(AntPathPatternMatcher.matches("/api/*/items", "/api/v1/items"));
        assertFalse(AntPathPatternMatcher.matches("/api/*/items", "/api/v1/v2/items"));
        assertTrue(AntPathPatternMatcher.matches("/static/**/*.js", "/static/js/app.js"));
        assertTrue(AntPathPatternMatcher.matches("/static/**/*.js", "/static/app.js"));
        assertTrue(AntPathPatternMatcher.matches("/v?/health", "/v2/health"));
    }

    @Test
    void extractsTemplateVariables() {
        var matcher = new AntPathPatternMatcher("/tenants/{tenantId}/orders/{orderId}");
        assertTrue(matcher.matches("/tenants/acme/orders/9001"));
        assertEquals(Map.of("tenantId", "acme", "orderId", "9001"),
                matcher.extractVariables("/tenants/acme/orders/9001"));
    }

    @Test
    void rejectsUnclosedBraceOrNonMatchingExtraction() {
        assertThrows(IllegalArgumentException.class, () -> new AntPathPatternMatcher("/users/{id"));
        var m = new AntPathPatternMatcher("/users/{id}");
        assertThrows(IllegalArgumentException.class, () -> m.extractVariables("/orders/1"));
    }
}
