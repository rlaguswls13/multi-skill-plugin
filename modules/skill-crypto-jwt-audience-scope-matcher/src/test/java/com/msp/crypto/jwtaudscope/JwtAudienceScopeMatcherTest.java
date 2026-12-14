package com.msp.crypto.jwtaudscope;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class JwtAudienceScopeMatcherTest {

    @Test
    void matchesAudiences() {
        List<String> aud = List.of("https://api.example.com", "billing-svc");
        assertTrue(JwtAudienceScopeMatcher.matchesAudience(aud, "billing-svc"));
        assertFalse(JwtAudienceScopeMatcher.matchesAudience(aud, "other-svc"));
        assertTrue(JwtAudienceScopeMatcher.matchesAnyAudience(aud, List.of("x", "https://api.example.com")));
    }

    @Test
    void matchesHierarchicalWildcardScopes() {
        Set<String> granted = JwtAudienceScopeMatcher.parseScopeString("orders:* billing:invoices:read");
        assertTrue(JwtAudienceScopeMatcher.hasScope(granted, "orders:read"));
        assertTrue(JwtAudienceScopeMatcher.hasScope(granted, "orders:write:refund"));
        assertTrue(JwtAudienceScopeMatcher.hasScope(granted, "billing:invoices:read"));
        assertFalse(JwtAudienceScopeMatcher.hasScope(granted, "billing:invoices:write"));
    }

    @Test
    void supportsGlobalWildcardAndAllScopesCheck() {
        assertTrue(JwtAudienceScopeMatcher.hasAllScopes(List.of("*"), List.of("a:b", "c:d")));
        assertFalse(JwtAudienceScopeMatcher.hasAllScopes(List.of("a:read"), List.of("a:read", "a:write")));
    }
}
