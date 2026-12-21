package com.msp.cloud.rateplan;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java SaaS Rate-Plan Tier Resolver.
 * Resolves effective requests-per-minute, burst capacity, and concurrency limits for a tenant
 * by merging plan tier defaults, per-tenant custom overrides, and per-endpoint cost multipliers.
 */
public final class RatePlanTierResolver {

    public record RateLimitQuota(int requestsPerMinute, int burstCapacity, int maxConcurrency) {
        public RateLimitQuota {
            if (requestsPerMinute <= 0 || burstCapacity <= 0 || maxConcurrency <= 0) {
                throw new IllegalArgumentException("All quota values must be > 0");
            }
        }
    }

    private final Map<String, RateLimitQuota> tierQuotas = new LinkedHashMap<>();
    private final Map<String, RateLimitQuota> tenantOverrides = new LinkedHashMap<>();
    private final Map<String, Double> endpointMultipliers = new LinkedHashMap<>();

    public RatePlanTierResolver defineTier(String tierName, RateLimitQuota quota) {
        if (tierName == null || tierName.isBlank()) throw new IllegalArgumentException("tierName blank");
        tierQuotas.put(tierName, Objects.requireNonNull(quota, "quota"));
        return this;
    }

    public RatePlanTierResolver setTenantOverride(String tenantId, RateLimitQuota quota) {
        if (tenantId == null || tenantId.isBlank()) throw new IllegalArgumentException("tenantId blank");
        tenantOverrides.put(tenantId, Objects.requireNonNull(quota, "quota"));
        return this;
    }

    public RatePlanTierResolver setEndpointMultiplier(String endpointPattern, double multiplier) {
        if (endpointPattern == null || endpointPattern.isBlank()) throw new IllegalArgumentException("endpoint blank");
        if (multiplier <= 0.0) throw new IllegalArgumentException("multiplier must be > 0");
        endpointMultipliers.put(endpointPattern, multiplier);
        return this;
    }

    public RateLimitQuota resolve(String tenantId, String tierName, String endpoint) {
        RateLimitQuota base = tenantOverrides.getOrDefault(tenantId, tierQuotas.get(tierName));
        if (base == null) {
            throw new IllegalArgumentException("Unknown rate-plan tier: " + tierName);
        }
        double mult = endpoint == null ? 1.0 : endpointMultipliers.getOrDefault(endpoint, 1.0);
        int rpm = Math.max(1, (int) Math.floor(base.requestsPerMinute() * mult));
        int burst = Math.max(1, (int) Math.floor(base.burstCapacity() * mult));
        int conc = Math.max(1, (int) Math.floor(base.maxConcurrency() * mult));
        return new RateLimitQuota(rpm, burst, conc);
    }
}
