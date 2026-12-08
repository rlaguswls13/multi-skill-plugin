# ☁️ starter-cloud-config

> **Cloud Native, Configuration, Feature Flags & Deployment Starter Bundle — Feature Flag Engine, Layered Dynamic Config, AWS ARN Parser/Builder, Kubernetes Resource Quantity Parser, and Kubernetes Label Selector Evaluator**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose cloud-native & deployment modules behind the unified `CloudConfigKit` facade.

## Included Modules
- `skill-cloud-feature-flag-engine` — Local feature flag evaluation engine with kill-switches, user/tenant allow & deny lists, attribute targeting rules, and deterministic SHA-256 percentage rollouts (`0..100%`)
- `skill-cloud-dynamic-config-layered` — Multi-layer priority configuration resolver (`DEFAULT < FILE < ENV < OVERRIDE`) with typed getters (`String`, `int`, `long`, `double`, `boolean`, `Duration`), provenance tracking, and fail-fast required key validation
- `skill-cloud-aws-arn-parser-builder` — Strict AWS ARN (`arn:partition:service:region:account-id:resource`) parser, validator, IAM wildcard matcher (`*`, `?`), and fluent builder
- `skill-cloud-k8s-resource-qty-parser` — Exact Kubernetes resource quantity parser & `BigDecimal`/`BigInteger` arithmetic (`500m`, `2`, `128Mi`, `2Gi`, `1.5G`, `1000Ki`), comparison, sum, and canonical formatting
- `skill-cloud-k8s-label-selector-eval` — Kubernetes label selector parser & evaluator supporting equality (`=`, `==`, `!=`) and set-based (`in`, `notin`, `exists`, `!exists`) requirements

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-cloud-config:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-cloud-config:2.0.0'
}
```

## Quick Start (`CloudConfigKit`)
```java
import com.msp.cloud.awsarn.AwsArn;
import com.msp.cloud.featureflag.AttributeCondition;
import com.msp.cloud.featureflag.EvaluationContext;
import com.msp.cloud.featureflag.FeatureFlagEngine;
import com.msp.cloud.featureflag.TargetingRule;
import com.msp.cloud.k8sqty.K8sQuantity;
import com.msp.cloud.layeredconfig.LayeredConfig;
import com.msp.starter.cloudconfig.CloudConfigKit;

import java.time.Duration;
import java.util.List;
import java.util.Map;

// 1. Local Feature Flag Evaluation (Kill-Switch, Targeting, Deterministic Rollout)
FeatureFlagEngine flags = CloudConfigKit.newFeatureFlagEngine();
flags.register(CloudConfigKit.flagBuilder("new-checkout")
        .allowTenant("vip-corp")
        .addRule(TargetingRule.allowWhen("pro-apac", List.of(
                AttributeCondition.equalsTo("plan", "pro"),
                AttributeCondition.startsWith("region", "ap-")
        )))
        .rolloutPercentage(20.0)
        .build());
boolean enabled = flags.isEnabled("new-checkout",
        CloudConfigKit.evalContext("user-42", "acme", Map.of("plan", "pro", "region", "ap-northeast-2")));

// 2. Layered Dynamic Configuration (DEFAULT < FILE < ENV < OVERRIDE)
LayeredConfig config = CloudConfigKit.configBuilder()
        .putDefaults(Map.of("http.timeout", "10s", "db.pool", "10"))
        .putFile(Map.of("http.timeout", "30s"))
        .putEnvWithPrefix(Map.of("APP_DB_POOL", "32"), "APP_")
        .build();
config.validateRequired("http.timeout", "db.pool");
Duration timeout = config.getDuration("http.timeout"); // PT30S (from FILE)

// 3. AWS ARN Strict Parser, Builder & Wildcard Matcher
AwsArn arn = CloudConfigKit.parseArn("arn:aws:s3:::prod-artifacts/releases/app.jar");
boolean allowed = CloudConfigKit.matchesArn("arn:aws:s3:::prod-artifacts/releases/*.jar", arn.toArnString());

// 4. Kubernetes Resource Quantity Parser & Exact Arithmetic
K8sQuantity totalCpu = CloudConfigKit.sumQuantities("500m", "1500m"); // 2000m -> "2"
K8sQuantity totalMem = CloudConfigKit.sumQuantities("512Mi", "512Mi"); // 1Gi

// 5. Kubernetes Label Selector Evaluation
boolean podMatches = CloudConfigKit.matchesLabels(
        "env in (prod, stage), tier!=frontend, canary, !deprecated",
        Map.of("env", "prod", "tier", "api", "canary", "true")); // true
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-cloud-feature-flag-engine:jar
.\gradlew.bat :modules:skill-cloud-dynamic-config-layered:jar
.\gradlew.bat :modules:skill-cloud-aws-arn-parser-builder:jar
.\gradlew.bat :modules:skill-cloud-k8s-resource-qty-parser:jar
.\gradlew.bat :modules:skill-cloud-k8s-label-selector-eval:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
