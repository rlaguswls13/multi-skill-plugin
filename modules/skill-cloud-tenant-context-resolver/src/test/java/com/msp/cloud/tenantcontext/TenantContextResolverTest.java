package com.msp.cloud.tenantcontext;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TenantContextResolverTest {

    private static String fakeJwt(String payloadJson) {
        String h = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));
        String p = Base64.getUrlEncoder().withoutPadding().encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        return "Bearer " + h + "." + p + ".sig";
    }

    @Test
    void resolvesHeaderFirstByDefaultPriority() {
        TenantContextResolver resolver = TenantContextResolver.builder().baseDomain("saas.io").build();
        TenantContextResolver.ResolutionResult res = resolver.resolve(
                TenantContextResolver.RequestInput.of(
                        Map.of("x-tenant-id", "acme-kr"),
                        "other.saas.io",
                        fakeJwt("{\"tenant_id\":\"jwt-tenant\"}")
                )).orElseThrow();

        assertEquals("acme-kr", res.tenantId());
        assertEquals(TenantContextResolver.Source.HEADER, res.source());
    }

    @Test
    void fallsBackToSubdomainWhenHeaderAbsent() {
        TenantContextResolver resolver = TenantContextResolver.builder().baseDomain("saas.io").build();
        TenantContextResolver.ResolutionResult res = resolver.resolve(
                TenantContextResolver.RequestInput.of(Map.of(), "beta-corp.saas.io:443", null)
        ).orElseThrow();

        assertEquals("beta-corp", res.tenantId());
        assertEquals(TenantContextResolver.Source.SUBDOMAIN, res.source());
    }

    @Test
    void fallsBackToJwtClaimWhenHeaderAndSubdomainAbsent() {
        TenantContextResolver resolver = TenantContextResolver.builder().baseDomain("saas.io").build();
        TenantContextResolver.ResolutionResult res = resolver.resolve(
                TenantContextResolver.RequestInput.of(Map.of(), "www.saas.io", fakeJwt("{\"sub\":\"u1\",\"tenant_id\":\"org_99\"}"))
        ).orElseThrow();

        assertEquals("org_99", res.tenantId());
        assertEquals(TenantContextResolver.Source.JWT_CLAIM, res.source());
    }

    @Test
    void rejectsInvalidTenantIdFormat() {
        TenantContextResolver resolver = TenantContextResolver.builder().build();
        assertThrows(IllegalArgumentException.class, () -> resolver.resolve(
                TenantContextResolver.RequestInput.of(Map.of("X-Tenant-Id", "../evil;drop"), null, null)));
    }

    @Test
    void supportsNestedAutoCloseableThreadLocalScope() {
        assertEquals(Optional.empty(), TenantContextResolver.TenantContext.current());
        try (TenantContextResolver.TenantContext.Scope outer = TenantContextResolver.TenantContext.open("tenant-A")) {
            assertEquals(Optional.of("tenant-A"), TenantContextResolver.TenantContext.current());
            try (TenantContextResolver.TenantContext.Scope inner = TenantContextResolver.TenantContext.open("tenant-B")) {
                assertEquals(Optional.of("tenant-B"), TenantContextResolver.TenantContext.current());
            }
            assertEquals(Optional.of("tenant-A"), TenantContextResolver.TenantContext.current());
        }
        assertEquals(Optional.empty(), TenantContextResolver.TenantContext.current());
    }
}
