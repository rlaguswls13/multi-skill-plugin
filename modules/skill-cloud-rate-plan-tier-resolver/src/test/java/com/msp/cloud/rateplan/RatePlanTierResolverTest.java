package com.msp.cloud.rateplan;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RatePlanTierResolverTest {

    @Test
    void resolvesTierQuotaWithEndpointMultiplier() {
        var resolver = new RatePlanTierResolver()
                .defineTier("PRO", new RatePlanTierResolver.RateLimitQuota(1000, 200, 50))
                .setEndpointMultiplier("/v1/export", 0.1);

        var normal = resolver.resolve("t1", "PRO", "/v1/items");
        assertEquals(1000, normal.requestsPerMinute());

        var heavy = resolver.resolve("t1", "PRO", "/v1/export");
        assertEquals(100, heavy.requestsPerMinute());
        assertEquals(20, heavy.burstCapacity());
    }

    @Test
    void appliesPerTenantOverrideOverTierDefault() {
        var resolver = new RatePlanTierResolver()
                .defineTier("FREE", new RatePlanTierResolver.RateLimitQuota(60, 10, 2))
                .setTenantOverride("vip-1", new RatePlanTierResolver.RateLimitQuota(5000, 500, 100));

        assertEquals(5000, resolver.resolve("vip-1", "FREE", "/api").requestsPerMinute());
    }

    @Test
    void rejectsUnknownTierOrInvalidQuota() {
        var resolver = new RatePlanTierResolver();
        assertThrows(IllegalArgumentException.class, () -> resolver.resolve("t1", "MISSING", "/a"));
        assertThrows(IllegalArgumentException.class, () -> new RatePlanTierResolver.RateLimitQuota(0, 10, 1));
    }
}
