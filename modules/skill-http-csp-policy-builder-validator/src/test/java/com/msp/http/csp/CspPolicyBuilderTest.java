package com.msp.http.csp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CspPolicyBuilderTest {

    @Test
    void buildsStrictCspHeaderWithZeroAuditFindings() {
        var builder = new CspPolicyBuilder()
                .defaultSrc("'self'")
                .scriptSrc("'self'", "'nonce-abc123'")
                .objectSrc("'none'")
                .frameAncestors("'none'")
                .upgradeInsecureRequests();

        String header = builder.build();
        assertEquals("default-src 'self'; script-src 'self' 'nonce-abc123'; object-src 'none'; frame-ancestors 'none'; upgrade-insecure-requests", header);
        assertTrue(builder.audit().isEmpty());
    }

    @Test
    void parsesAndFlagsUnsafeDirectives() {
        var parsed = CspPolicyBuilder.parse("script-src * 'unsafe-inline' 'unsafe-eval'");
        var findings = parsed.audit();
        assertTrue(findings.size() >= 4);
    }

    @Test
    void rejectsHeaderInjectionCharacters() {
        assertThrows(IllegalArgumentException.class,
                () -> new CspPolicyBuilder().defaultSrc("'self'; script-src *"));
    }
}
