package com.msp.cloud.featureflag;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe local feature flag evaluation engine.
 *
 * <p>Evaluation precedence:
 * <ol>
 *   <li>Missing flag -> {@code false} ({@link EvaluationReason#FLAG_NOT_FOUND})</li>
 *   <li>Master kill-switch ({@code enabled == false}) -> {@code false} ({@link EvaluationReason#KILL_SWITCH_DISABLED})</li>
 *   <li>User deny list -> {@code false} ({@link EvaluationReason#USER_DENY_LIST})</li>
 *   <li>Tenant deny list -> {@code false} ({@link EvaluationReason#TENANT_DENY_LIST})</li>
 *   <li>User allow list -> {@code true} ({@link EvaluationReason#USER_ALLOW_LIST})</li>
 *   <li>Tenant allow list -> {@code true} ({@link EvaluationReason#TENANT_ALLOW_LIST})</li>
 *   <li>Attribute targeting rules (first matching rule wins; supports rule-level percentage rollout)</li>
 *   <li>Flag-level deterministic SHA-256 percentage rollout (0..100%)</li>
 *   <li>Flag default value ({@link EvaluationReason#DEFAULT})</li>
 * </ol>
 */
public final class FeatureFlagEngine {

    private static final int BUCKET_SCALE = 10_000;

    private final ConcurrentHashMap<String, FeatureFlag> flags = new ConcurrentHashMap<>();

    public FeatureFlagEngine() {
    }

    public FeatureFlagEngine(Collection<FeatureFlag> initialFlags) {
        if (initialFlags != null) {
            for (FeatureFlag flag : initialFlags) {
                register(flag);
            }
        }
    }

    public FeatureFlagEngine register(FeatureFlag flag) {
        Objects.requireNonNull(flag, "flag must not be null");
        flags.put(flag.key(), flag);
        return this;
    }

    public boolean unregister(String key) {
        if (key == null) {
            return false;
        }
        return flags.remove(key) != null;
    }

    public Optional<FeatureFlag> getFlag(String key) {
        if (key == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(flags.get(key));
    }

    public Map<String, FeatureFlag> allFlags() {
        return Collections.unmodifiableMap(flags);
    }

    public boolean isEnabled(String flagKey, EvaluationContext context) {
        return evaluate(flagKey, context).enabled();
    }

    public EvaluationResult evaluate(String flagKey, EvaluationContext context) {
        if (flagKey == null || flagKey.isBlank()) {
            throw new IllegalArgumentException("flagKey must not be null or blank");
        }
        EvaluationContext ctx = context == null ? EvaluationContext.empty() : context;
        FeatureFlag flag = flags.get(flagKey);
        if (flag == null) {
            return new EvaluationResult(flagKey, false, EvaluationReason.FLAG_NOT_FOUND, null, -1.0);
        }
        if (!flag.enabled()) {
            return new EvaluationResult(flagKey, false, EvaluationReason.KILL_SWITCH_DISABLED, null, -1.0);
        }

        String userId = ctx.userId();
        String tenantId = ctx.tenantId();

        if (userId != null && flag.denyUsers().contains(userId)) {
            return new EvaluationResult(flagKey, false, EvaluationReason.USER_DENY_LIST, null, -1.0);
        }
        if (tenantId != null && flag.denyTenants().contains(tenantId)) {
            return new EvaluationResult(flagKey, false, EvaluationReason.TENANT_DENY_LIST, null, -1.0);
        }
        if (userId != null && flag.allowUsers().contains(userId)) {
            return new EvaluationResult(flagKey, true, EvaluationReason.USER_ALLOW_LIST, null, -1.0);
        }
        if (tenantId != null && flag.allowTenants().contains(tenantId)) {
            return new EvaluationResult(flagKey, true, EvaluationReason.TENANT_ALLOW_LIST, null, -1.0);
        }

        // Attribute targeting rules
        for (TargetingRule rule : flag.rules()) {
            if (rule.matches(ctx)) {
                if (!rule.serveValue()) {
                    return new EvaluationResult(flagKey, false, EvaluationReason.TARGETING_RULE_MATCH, rule.name(), -1.0);
                }
                if (rule.rolloutPercentage() >= 100.0) {
                    return new EvaluationResult(flagKey, true, EvaluationReason.TARGETING_RULE_MATCH, rule.name(), -1.0);
                }
                if (rule.rolloutPercentage() <= 0.0) {
                    return new EvaluationResult(flagKey, false, EvaluationReason.TARGETING_RULE_ROLLOUT_MISS, rule.name(), -1.0);
                }
                String subject = ctx.bucketingKey();
                if (subject == null) {
                    return new EvaluationResult(flagKey, false, EvaluationReason.TARGETING_RULE_ROLLOUT_MISS, rule.name(), -1.0);
                }
                double bucket = computeBucket(flag.salt() + ":" + rule.name(), flag.key(), subject);
                boolean matched = bucket < rule.rolloutPercentage();
                return new EvaluationResult(
                        flagKey,
                        matched,
                        matched ? EvaluationReason.TARGETING_RULE_MATCH : EvaluationReason.TARGETING_RULE_ROLLOUT_MISS,
                        rule.name(),
                        bucket
                );
            }
        }

        // Flag-level percentage rollout
        double rollout = flag.rolloutPercentage();
        if (rollout > 0.0) {
            if (rollout >= 100.0) {
                return new EvaluationResult(flagKey, true, EvaluationReason.PERCENTAGE_ROLLOUT_MATCH, null, 0.0);
            }
            String subject = ctx.bucketingKey();
            if (subject != null) {
                double bucket = computeBucket(flag.salt(), flag.key(), subject);
                boolean matched = bucket < rollout;
                return new EvaluationResult(
                        flagKey,
                        matched,
                        matched ? EvaluationReason.PERCENTAGE_ROLLOUT_MATCH : EvaluationReason.PERCENTAGE_ROLLOUT_MISS,
                        null,
                        bucket
                );
            }
        }

        return new EvaluationResult(flagKey, flag.defaultValue(), EvaluationReason.DEFAULT, null, -1.0);
    }

    /**
     * Computes a deterministic bucket in {@code [0.0, 100.0)} using SHA-256 hashing of
     * {@code salt + ":" + flagKey + ":" + subjectId}.
     */
    public static double computeBucket(String salt, String flagKey, String subjectId) {
        Objects.requireNonNull(salt, "salt must not be null");
        Objects.requireNonNull(flagKey, "flagKey must not be null");
        if (subjectId == null || subjectId.isBlank()) {
            throw new IllegalArgumentException("subjectId must not be null or blank");
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + flagKey + ":" + subjectId).getBytes(StandardCharsets.UTF_8));
            long unsigned32 = ((digest[0] & 0xFFL) << 24)
                    | ((digest[1] & 0xFFL) << 16)
                    | ((digest[2] & 0xFFL) << 8)
                    | (digest[3] & 0xFFL);
            return (unsigned32 % BUCKET_SCALE) / 100.0;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 MessageDigest unavailable", e);
        }
    }
}
