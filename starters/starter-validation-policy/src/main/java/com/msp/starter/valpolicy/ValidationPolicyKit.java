package com.msp.starter.valpolicy;

import com.msp.val.abac.AbacDecision;
import com.msp.val.abac.AbacPolicy;
import com.msp.val.abac.AbacPolicyEngine;
import com.msp.val.abac.AbacRequest;
import com.msp.val.abac.CombiningAlgorithm;
import com.msp.val.crlfguard.CrlfInspectionResult;
import com.msp.val.crlfguard.HeaderCrlfInjectionGuard;
import com.msp.val.maskpolicy.DataMaskingPolicyEngine;
import com.msp.val.maskpolicy.MaskingRule;
import com.msp.val.rbac.EffectivePermissions;
import com.msp.val.rbac.RbacDecision;
import com.msp.val.rbac.RbacHierarchyEvaluator;
import com.msp.val.semverrange.SemVer;
import com.msp.val.semverrange.SemVerRangeMatcher;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Unified zero-dependency Java 21 facade for Group G16 (Validation, Rule Engine, ABAC/RBAC Policy & Data Masking).
 */
public final class ValidationPolicyKit {

    private ValidationPolicyKit() {
    }

    // --- 1. Hierarchical RBAC Evaluator ---

    public static RbacHierarchyEvaluator.Builder rbacBuilder() {
        return RbacHierarchyEvaluator.builder();
    }

    public static RbacDecision evaluateRbac(
            RbacHierarchyEvaluator evaluator,
            Collection<String> assignedRoles,
            String permission) {
        return evaluator.evaluate(assignedRoles, permission);
    }

    public static boolean isRbacAllowed(
            RbacHierarchyEvaluator evaluator,
            Collection<String> assignedRoles,
            String permission) {
        return evaluator.isAllowed(assignedRoles, permission);
    }

    public static EffectivePermissions resolveEffectivePermissions(
            RbacHierarchyEvaluator evaluator,
            Collection<String> assignedRoles) {
        return evaluator.resolveEffectivePermissions(assignedRoles);
    }

    // --- 2. ABAC Policy Engine (PDP) ---

    public static AbacPolicyEngine abacEngine(CombiningAlgorithm algorithm, List<AbacPolicy> policies) {
        return new AbacPolicyEngine(algorithm, policies);
    }

    public static AbacRequest.Builder abacRequest() {
        return AbacRequest.builder();
    }

    public static AbacDecision evaluateAbac(AbacPolicyEngine engine, AbacRequest request) {
        return engine.evaluate(request);
    }

    // --- 3. NPM/Maven SemVer Range Matcher ---

    public static SemVer parseSemVer(String version) {
        return SemVer.parse(version);
    }

    public static boolean satisfiesSemVer(String version, String range) {
        return SemVerRangeMatcher.satisfies(version, range);
    }

    public static Optional<String> maxSatisfyingSemVer(Collection<String> versions, String range) {
        return SemVerRangeMatcher.maxSatisfying(versions, range);
    }

    // --- 4. Declarative Data Masking Policy Engine ---

    public static DataMaskingPolicyEngine.Builder maskingBuilder() {
        return DataMaskingPolicyEngine.builder();
    }

    public static DataMaskingPolicyEngine maskingEngine(List<MaskingRule> rules) {
        return new DataMaskingPolicyEngine(rules);
    }

    public static Map<String, Object> maskData(DataMaskingPolicyEngine engine, Map<String, Object> payload) {
        return engine.mask(payload);
    }

    // --- 5. HTTP Header CRLF Injection Guard ---

    public static boolean isHeaderSafe(String value) {
        return HeaderCrlfInjectionGuard.isSafe(value);
    }

    public static CrlfInspectionResult inspectHeader(String value) {
        return HeaderCrlfInjectionGuard.inspect(value);
    }

    public static String requireSafeHeader(String headerName, String headerValue) {
        return HeaderCrlfInjectionGuard.requireSafe(headerName, headerValue);
    }

    public static Map<String, String> validateHeaders(Map<String, String> headers) {
        return HeaderCrlfInjectionGuard.validateHeaders(headers);
    }

    public static String sanitizeHeader(String value) {
        return HeaderCrlfInjectionGuard.sanitize(value);
    }
}
