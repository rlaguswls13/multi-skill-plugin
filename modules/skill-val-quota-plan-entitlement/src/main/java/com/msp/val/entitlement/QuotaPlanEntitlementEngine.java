package com.msp.val.entitlement;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Subscription plan feature entitlement and usage quota evaluator.
 */
public final class QuotaPlanEntitlementEngine {

    public record PlanSpec(String planId, Set<String> features, Map<String, Long> quotas) {
        public PlanSpec {
            Objects.requireNonNull(planId, "planId must not be null");
            features = Set.copyOf(Objects.requireNonNull(features));
            quotas = Map.copyOf(Objects.requireNonNull(quotas));
        }
    }

    public record QuotaCheckResult(boolean allowed, long limit, long remaining) {
    }

    private final Map<String, PlanSpec> plans = new HashMap<>();

    public QuotaPlanEntitlementEngine registerPlan(PlanSpec spec) {
        plans.put(spec.planId(), spec);
        return this;
    }

    public boolean hasFeature(String planId, String feature) {
        PlanSpec spec = plans.get(planId);
        return spec != null && (spec.features().contains("*") || spec.features().contains(feature));
    }

    public QuotaCheckResult checkQuota(String planId, String metric, long currentUsage, long requestedDelta) {
        if (currentUsage < 0 || requestedDelta < 0) {
            throw new IllegalArgumentException("Usage and delta must be >= 0");
        }
        PlanSpec spec = plans.get(planId);
        if (spec == null) return new QuotaCheckResult(false, 0L, 0L);
        Long limit = spec.quotas().get(metric);
        if (limit == null) return new QuotaCheckResult(false, 0L, 0L);
        if (limit < 0) return new QuotaCheckResult(true, -1L, Long.MAX_VALUE); // unlimited
        long after = currentUsage + requestedDelta;
        return new QuotaCheckResult(after <= limit, limit, Math.max(0L, limit - after));
    }
}
