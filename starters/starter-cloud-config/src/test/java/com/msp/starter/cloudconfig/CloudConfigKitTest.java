package com.msp.starter.cloudconfig;

import com.msp.cloud.awsarn.AwsArn;
import com.msp.cloud.featureflag.AttributeCondition;
import com.msp.cloud.featureflag.EvaluationContext;
import com.msp.cloud.featureflag.EvaluationReason;
import com.msp.cloud.featureflag.EvaluationResult;
import com.msp.cloud.featureflag.FeatureFlagEngine;
import com.msp.cloud.featureflag.TargetingRule;
import com.msp.cloud.k8sqty.K8sQuantity;
import com.msp.cloud.k8sselector.LabelSelector;
import com.msp.cloud.layeredconfig.ConfigLayer;
import com.msp.cloud.layeredconfig.LayeredConfig;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CloudConfigKitTest {

    @Test
    void featureFlagEvaluationViaFacade() {
        FeatureFlagEngine engine = CloudConfigKit.newFeatureFlagEngine();
        engine.register(CloudConfigKit.flagBuilder("progressive-checkout")
                .allowTenant("vip-corp")
                .addRule(TargetingRule.allowWhen("apac-beta", List.of(
                        AttributeCondition.startsWith("region", "ap-"),
                        AttributeCondition.equalsTo("tier", "pro")
                )))
                .rolloutPercentage(15.0)
                .build());

        EvaluationContext ctx = CloudConfigKit.evalContext("user-9", "std-corp",
                Map.of("region", "ap-northeast-2", "tier", "pro"));
        EvaluationResult res = engine.evaluate("progressive-checkout", ctx);
        assertTrue(res.enabled());
        assertEquals(EvaluationReason.TARGETING_RULE_MATCH, res.reason());

        double bucket = CloudConfigKit.computeRolloutBucket("salt", "progressive-checkout", "user-9");
        assertTrue(bucket >= 0.0 && bucket < 100.0);
    }

    @Test
    void layeredConfigResolutionAndProvenanceViaFacade() {
        LayeredConfig cfg = CloudConfigKit.configBuilder()
                .putDefaults(Map.of("http.timeout", "10s", "db.pool", "8"))
                .putFile(Map.of("http.timeout", "30s"))
                .putEnvWithPrefix(Map.of("SVC_DB_POOL", "32"), "SVC_")
                .build();

        cfg.validateRequired("http.timeout", "db.pool");
        assertEquals(Duration.ofSeconds(30), cfg.getDuration("http.timeout"));
        assertEquals(ConfigLayer.FILE, cfg.getSourceLayer("http.timeout").orElseThrow());
        assertEquals(32, cfg.getInt("db.pool"));
        assertEquals(ConfigLayer.ENV, cfg.getSourceLayer("db.pool").orElseThrow());
        assertEquals(Duration.ofMillis(500), CloudConfigKit.parseConfigDuration("500ms"));
    }

    @Test
    void awsArnParseBuildAndWildcardMatchViaFacade() {
        AwsArn built = CloudConfigKit.arnBuilder()
                .service("s3")
                .resourceWithSlash("deploy-artifacts", "prod/service-a.jar")
                .build();

        assertTrue(CloudConfigKit.isValidArn(built.toArnString()));
        assertEquals(built, CloudConfigKit.parseArn("arn:aws:s3:::deploy-artifacts/prod/service-a.jar"));
        assertTrue(CloudConfigKit.matchesArn("arn:aws:s3:::deploy-artifacts/prod/*.jar", built.toArnString()));
        assertFalse(CloudConfigKit.matchesArn("arn:aws:s3:::deploy-artifacts/dev/*.jar", built.toArnString()));
    }

    @Test
    void k8sQuantityParsingSumAndCompareViaFacade() {
        K8sQuantity totalCpu = CloudConfigKit.sumQuantities("500m", "750m", "1.25");
        assertEquals(BigInteger.valueOf(2500), totalCpu.toMillicores());
        assertEquals("2500m", totalCpu.toCanonicalString());

        K8sQuantity totalMem = CloudConfigKit.sumQuantities("512Mi", "512Mi", "1Gi");
        assertEquals("2Gi", totalMem.toCanonicalString());
        assertTrue(CloudConfigKit.compareQuantities("2Gi", "2G") > 0);
    }

    @Test
    void k8sLabelSelectorMatchingViaFacade() {
        String selector = "env in (prod, stage), tier!=frontend, canary, !deprecated";
        assertTrue(CloudConfigKit.matchesLabels(selector, Map.of("env", "prod", "tier", "api", "canary", "true")));
        assertFalse(CloudConfigKit.matchesLabels(selector, Map.of("env", "prod", "tier", "frontend", "canary", "true")));

        LabelSelector parsed = CloudConfigKit.parseLabelSelector(selector);
        assertEquals(4, parsed.requirements().size());
    }

    @Test
    void endToEndCloudNativeCanaryDeploymentWorkflow() {
        // 1. Resolve layered deployment config
        LayeredConfig config = CloudConfigKit.configBuilder()
                .putDefaults(Map.of(
                        "deploy.selector", "env=prod, app in (checkout, billing), !deprecated",
                        "deploy.cpu.budget", "4",
                        "deploy.artifact.policy", "arn:aws:s3:::prod-releases/checkout-*.jar",
                        "deploy.timeout", "2m"
                ))
                .putOverrides(Map.of("deploy.cpu.budget", "3"))
                .build();
        config.validateRequired("deploy.selector", "deploy.cpu.budget", "deploy.artifact.policy", "deploy.timeout");

        // 2. Validate artifact ARN against IAM policy pattern
        String artifactArn = "arn:aws:s3:::prod-releases/checkout-2.4.0.jar";
        assertTrue(CloudConfigKit.matchesArn(config.getString("deploy.artifact.policy"), artifactArn));

        // 3. Check cluster pod target eligibility via K8s label selector
        Map<String, String> podLabels = Map.of("env", "prod", "app", "checkout", "version", "2.4.0");
        assertTrue(CloudConfigKit.matchesLabels(config.getString("deploy.selector"), podLabels));

        // 4. Verify CPU quota fits within overridden budget (3 cores = 3000m)
        K8sQuantity requested = CloudConfigKit.sumQuantities("500m", "1", "1250m");
        K8sQuantity budget = CloudConfigKit.parseQuantity(config.getString("deploy.cpu.budget"));
        assertTrue(requested.isLessThan(budget));

        // 5. Evaluate canary feature flag for deployment traffic
        FeatureFlagEngine flags = CloudConfigKit.newFeatureFlagEngine();
        flags.register(CloudConfigKit.flagBuilder("checkout-v2-canary")
                .allowUser("qa-lead")
                .rolloutPercentage(10.0)
                .build());
        assertTrue(flags.isEnabled("checkout-v2-canary", CloudConfigKit.evalContext("qa-lead", "internal", Map.of())));
    }
}
