package com.msp.starter.cloudconfig;

import com.msp.cloud.awsarn.AwsArn;
import com.msp.cloud.awsarn.AwsArnMatcher;
import com.msp.cloud.featureflag.EvaluationContext;
import com.msp.cloud.featureflag.FeatureFlag;
import com.msp.cloud.featureflag.FeatureFlagEngine;
import com.msp.cloud.k8sqty.K8sQuantity;
import com.msp.cloud.k8sselector.LabelSelector;
import com.msp.cloud.layeredconfig.LayeredConfig;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Unified Facade Kit for {@code starter-cloud-config} (Group G20 — Cloud Native,
 * Configuration, Feature Flags &amp; Deployment).
 *
 * <p>Aggregates 5 zero-dependency Java 21 single-skill modules:
 * <ul>
 *   <li>{@code skill-cloud-feature-flag-engine} — Local feature flags with kill-switches, allow/deny lists, targeting rules &amp; SHA-256 rollouts</li>
 *   <li>{@code skill-cloud-dynamic-config-layered} — Multi-layer config resolver ({@code DEFAULT < FILE < ENV < OVERRIDE}) with provenance &amp; fail-fast validation</li>
 *   <li>{@code skill-cloud-aws-arn-parser-builder} — Strict AWS ARN parser, validator, wildcard matcher &amp; fluent builder</li>
 *   <li>{@code skill-cloud-k8s-resource-qty-parser} — Exact Kubernetes CPU/Memory quantity parser, arithmetic &amp; canonical formatting</li>
 *   <li>{@code skill-cloud-k8s-label-selector-eval} — Kubernetes equality &amp; set-based label selector parser &amp; evaluator</li>
 * </ul>
 */
public final class CloudConfigKit {

    private CloudConfigKit() {
    }

    // -------------------------------------------------------------------------
    // 1. Feature Flag Engine
    // -------------------------------------------------------------------------

    public static FeatureFlagEngine newFeatureFlagEngine() {
        return new FeatureFlagEngine();
    }

    public static FeatureFlagEngine newFeatureFlagEngine(Collection<FeatureFlag> flags) {
        return new FeatureFlagEngine(flags);
    }

    public static FeatureFlag.Builder flagBuilder(String flagKey) {
        return FeatureFlag.builder(flagKey);
    }

    public static EvaluationContext evalContext(String userId, String tenantId, Map<String, String> attributes) {
        return EvaluationContext.of(userId, tenantId, attributes);
    }

    public static double computeRolloutBucket(String salt, String flagKey, String subjectId) {
        return FeatureFlagEngine.computeBucket(salt, flagKey, subjectId);
    }

    // -------------------------------------------------------------------------
    // 2. Layered Dynamic Config
    // -------------------------------------------------------------------------

    public static LayeredConfig.Builder configBuilder() {
        return LayeredConfig.builder();
    }

    public static Duration parseConfigDuration(String rawDuration) {
        return LayeredConfig.parseDuration(rawDuration);
    }

    // -------------------------------------------------------------------------
    // 3. AWS ARN Parser, Validator, Matcher & Builder
    // -------------------------------------------------------------------------

    public static AwsArn parseArn(String arn) {
        return AwsArn.parse(arn);
    }

    public static boolean isValidArn(String arn) {
        return AwsArn.isValid(arn);
    }

    public static AwsArn.Builder arnBuilder() {
        return AwsArn.builder();
    }

    public static boolean matchesArn(String arnWildcardPattern, String candidateArn) {
        return AwsArnMatcher.matches(arnWildcardPattern, candidateArn);
    }

    // -------------------------------------------------------------------------
    // 4. Kubernetes Resource Quantity Parser & Arithmetic
    // -------------------------------------------------------------------------

    public static K8sQuantity parseQuantity(String quantity) {
        return K8sQuantity.parse(quantity);
    }

    public static K8sQuantity sumQuantities(String... quantities) {
        List<K8sQuantity> parsed = Arrays.stream(quantities)
                .map(K8sQuantity::parse)
                .toList();
        return K8sQuantity.sum(parsed);
    }

    public static int compareQuantities(String a, String b) {
        return K8sQuantity.parse(a).compareTo(K8sQuantity.parse(b));
    }

    public static K8sQuantity quantityOfMillicores(long millicores) {
        return K8sQuantity.ofMillicores(millicores);
    }

    public static K8sQuantity quantityOfBytes(long bytes) {
        return K8sQuantity.ofBytes(bytes);
    }

    // -------------------------------------------------------------------------
    // 5. Kubernetes Label Selector Parser & Evaluator
    // -------------------------------------------------------------------------

    public static LabelSelector parseLabelSelector(String expression) {
        return LabelSelector.parse(expression);
    }

    public static boolean matchesLabels(String selectorExpression, Map<String, String> labels) {
        return LabelSelector.parse(selectorExpression).matches(labels);
    }
}
