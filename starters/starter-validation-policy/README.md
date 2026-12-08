# 🛡️ starter-validation-policy

> **Validation, Rule Engine, ABAC/RBAC Policy & Data Masking Starter Bundle — Hierarchical RBAC, ABAC PDP, NPM/Maven SemVer Range Matcher, Declarative Data Masking Policy Engine, and HTTP CRLF Injection Guard**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose authorization, validation, and compliance modules behind the unified `ValidationPolicyKit` facade.

## Included Modules
- `skill-val-rbac-hierarchy-evaluator` (`com.msp.val.rbac`) — Hierarchical RBAC evaluator with transitive role inheritance, cycle protection, wildcard permissions (`orders:*`, `orders:*:read`, `*`), explicit deny precedence, and effective permission resolution
- `skill-val-abac-policy-engine` (`com.msp.val.abac`) — Attribute-Based Access Control (ABAC) Policy Decision Point (PDP) evaluating subject/resource/action/environment predicates with `DENY_OVERRIDES`, `PERMIT_OVERRIDES`, and `FIRST_APPLICABLE` combining algorithms
- `skill-val-semver-range-npm-matcher` (`com.msp.val.semverrange`) — NPM/Maven-style SemVer range matcher supporting `^1.2.3`, `~1.2.3`, `>=1.0.0 <2.0.0`, `1.2.x`, `*`, hyphen ranges, `||` OR unions, and `maxSatisfying(versions, range)`
- `skill-val-data-masking-policy-engine` (`com.msp.val.maskpolicy`) — Declarative field-level data masking policy engine supporting `PARTIAL_KEEP_ENDS`, `EMAIL_MASK`, `PHONE_MASK`, `SHA256_HASH`, `REDACT`, and `NULLIFY` over nested Maps and Lists
- `skill-val-header-crlf-injection-guard` (`com.msp.val.crlfguard`) — HTTP response-splitting & CRLF injection guard detecting raw `\r`/`\n`, URL-encoded `%0d`/`%0a`, and Unicode line separators (`\u2028`, `\u2029`) with strict validation and fixed-point sanitization

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-validation-policy:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-validation-policy:2.0.0'
}
```

## Quick Start (`ValidationPolicyKit`)
```java
import com.msp.starter.valpolicy.ValidationPolicyKit;
import com.msp.val.abac.AbacDecision;
import com.msp.val.abac.AbacPolicy;
import com.msp.val.abac.AbacPolicyEngine;
import com.msp.val.abac.AbacPredicates;
import com.msp.val.abac.CombiningAlgorithm;
import com.msp.val.maskpolicy.DataMaskingPolicyEngine;
import com.msp.val.maskpolicy.MaskingRule;
import com.msp.val.maskpolicy.MaskingStrategy;
import com.msp.val.rbac.RbacHierarchyEvaluator;

import java.util.List;
import java.util.Map;
import java.util.Optional;

// 1. Hierarchical RBAC with Wildcards & Explicit Deny
RbacHierarchyEvaluator rbac = ValidationPolicyKit.rbacBuilder()
        .addRole("viewer", List.of(), List.of("orders:read"))
        .addRole("manager", List.of("viewer"), List.of("orders:*"), List.of("orders:purge"))
        .build();
boolean canRefund = ValidationPolicyKit.isRbacAllowed(rbac, List.of("manager"), "orders:refund"); // true
boolean canPurge = ValidationPolicyKit.isRbacAllowed(rbac, List.of("manager"), "orders:purge");   // false (explicit deny)

// 2. ABAC Policy Decision Point (PDP)
AbacPolicyEngine pdp = ValidationPolicyKit.abacEngine(
        CombiningAlgorithm.DENY_OVERRIDES,
        List.of(
                AbacPolicy.permit("p-dept", "Same department read",
                        AbacPredicates.subjectResourceMatch("department", "department")),
                AbacPolicy.deny("p-offhours", "Block confidential access outside 09-18h",
                        AbacPredicates.resourceEquals("classification", "CONFIDENTIAL")
                                .and(AbacPredicates.envNumberBetween("hour", 9, 18).negate()))
        ));
AbacDecision decision = ValidationPolicyKit.evaluateAbac(pdp, ValidationPolicyKit.abacRequest()
        .subject("department", "finance")
        .resource("department", "finance")
        .resource("classification", "CONFIDENTIAL")
        .environment("hour", 22)
        .build()); // DENY (p-offhours)

// 3. NPM/Maven SemVer Range Matcher
boolean ok = ValidationPolicyKit.satisfiesSemVer("1.4.2", "^1.2.0"); // true
Optional<String> latest = ValidationPolicyKit.maxSatisfyingSemVer(
        List.of("1.2.1", "1.4.9", "2.0.0"), "~1.2.0 || ^1.3.0"); // Optional["1.4.9"]

// 4. Declarative Data Masking Policy Engine
DataMaskingPolicyEngine masker = ValidationPolicyKit.maskingBuilder()
        .rule("customer.email", MaskingStrategy.EMAIL_MASK)
        .rule("customer.phone", MaskingStrategy.PHONE_MASK)
        .rule(MaskingRule.partialKeepEnds("customer.card", 4, 4))
        .rule("password", MaskingStrategy.REDACT)
        .build();
Map<String, Object> masked = ValidationPolicyKit.maskData(masker, Map.of(
        "customer", Map.of("email", "alice@acme.com", "phone", "010-1234-5678", "card", "4111-2222-3333-4444"),
        "password", "s3cr3t"
));

// 5. HTTP Header CRLF Injection Guard
String safeRedirect = ValidationPolicyKit.sanitizeHeader("/home%0d%0aSet-Cookie:evil=1");
ValidationPolicyKit.requireSafeHeader("Location", safeRedirect);
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-val-rbac-hierarchy-evaluator:jar
.\gradlew.bat :modules:skill-val-abac-policy-engine:jar
.\gradlew.bat :modules:skill-val-semver-range-npm-matcher:jar
.\gradlew.bat :modules:skill-val-data-masking-policy-engine:jar
.\gradlew.bat :modules:skill-val-header-crlf-injection-guard:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
