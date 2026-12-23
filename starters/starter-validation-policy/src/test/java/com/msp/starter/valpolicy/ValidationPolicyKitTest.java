package com.msp.starter.valpolicy;

import com.msp.val.abac.AbacDecision;
import com.msp.val.abac.AbacPolicy;
import com.msp.val.abac.AbacPolicyEngine;
import com.msp.val.abac.AbacPredicates;
import com.msp.val.abac.AbacRequest;
import com.msp.val.abac.CombiningAlgorithm;
import com.msp.val.abac.DecisionEffect;
import com.msp.val.aclbitmask.AclEvaluation;
import com.msp.val.aclbitmask.AclPermission;
import com.msp.val.aclbitmask.AclPrincipal;
import com.msp.val.aclbitmask.ResourceAcl;
import com.msp.val.crlfguard.CrlfInjectionException;
import com.msp.val.decisiontable.ColumnPredicate;
import com.msp.val.decisiontable.DecisionResult;
import com.msp.val.decisiontable.DecisionTableEngine;
import com.msp.val.decisiontable.HitPolicy;
import com.msp.val.fluent.FluentValidator;
import com.msp.val.fluent.ValidationMode;
import com.msp.val.fluent.ValidationResult;
import com.msp.val.invariant.CrossFieldInvariantGuard;
import com.msp.val.invariant.InvariantResult;
import com.msp.val.kraddress.AddressType;
import com.msp.val.kraddress.AddressValidationResult;
import com.msp.val.kraddress.KoreanRegion;
import com.msp.val.krid.DriverLicenseValidationResult;
import com.msp.val.krid.KoreanIdMaskingStyle;
import com.msp.val.krid.PassportType;
import com.msp.val.krid.PassportValidationResult;
import com.msp.val.krplate.PlateFormat;
import com.msp.val.krplate.UsageType;
import com.msp.val.krplate.VehiclePlateResult;
import com.msp.val.maskpolicy.DataMaskingPolicyEngine;
import com.msp.val.maskpolicy.MaskingRule;
import com.msp.val.maskpolicy.MaskingStrategy;
import com.msp.val.rbac.Effect;
import com.msp.val.rbac.RbacDecision;
import com.msp.val.rbac.RbacHierarchyEvaluator;
import com.msp.val.rebac.CheckResult;
import com.msp.val.rebac.ZanzibarRebacGraph;
import com.msp.val.ruleengine.ExecutionMode;
import com.msp.val.ruleengine.ForwardChainingRuleEngine;
import com.msp.val.ruleengine.RuleExecutionReport;
import com.msp.val.specdsl.EvaluationNode;
import com.msp.val.specdsl.Specification;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ValidationPolicyKitTest {

    @Test
    void rbacFacadeEvaluatesInheritanceWildcardsAndExplicitDeny() {
        RbacHierarchyEvaluator rbac = ValidationPolicyKit.rbacBuilder()
                .addRole("viewer", List.of(), List.of("orders:read"))
                .addRole("manager", List.of("viewer"), List.of("orders:*"), List.of("orders:purge"))
                .build();

        assertTrue(ValidationPolicyKit.isRbacAllowed(rbac, List.of("manager"), "orders:refund"));
        RbacDecision denied = ValidationPolicyKit.evaluateRbac(rbac, List.of("manager"), "orders:purge");
        assertEquals(Effect.DENY, denied.effect());
        assertEquals(2, ValidationPolicyKit.resolveEffectivePermissions(rbac, List.of("manager")).roles().size());
    }

    @Test
    void abacFacadeEvaluatesDenyOverridesPolicyDecisionPoint() {
        AbacPolicyEngine pdp = ValidationPolicyKit.abacEngine(
                CombiningAlgorithm.DENY_OVERRIDES,
                List.of(
                        AbacPolicy.permit("p-owner", "Resource owner permit",
                                AbacPredicates.subjectResourceMatch("userId", "ownerId")),
                        AbacPolicy.deny("p-suspended", "Block suspended account",
                                AbacPredicates.subjectEquals("status", "SUSPENDED"))
                ));

        AbacRequest request = ValidationPolicyKit.abacRequest()
                .subject("userId", "u-42")
                .subject("status", "SUSPENDED")
                .resource("ownerId", "u-42")
                .action("op", "update")
                .build();

        AbacDecision decision = ValidationPolicyKit.evaluateAbac(pdp, request);
        assertEquals(DecisionEffect.DENY, decision.effect());
        assertEquals("p-suspended", decision.decidingPolicyId());
    }

    @Test
    void semVerRangeFacadeMatchesAndSelectsMaxSatisfying() {
        assertTrue(ValidationPolicyKit.satisfiesSemVer("1.4.2", "^1.2.0"));
        assertFalse(ValidationPolicyKit.satisfiesSemVer("2.0.0", "^1.2.0"));

        Optional<String> best = ValidationPolicyKit.maxSatisfyingSemVer(
                List.of("1.2.1", "1.3.0", "2.0.5", "2.4.1", "3.0.0"),
                "~1.2.0 || ^2.0.0");
        assertEquals(Optional.of("2.4.1"), best);
        assertEquals(2, ValidationPolicyKit.parseSemVer(best.orElseThrow()).major());
    }

    @Test
    void dataMaskingFacadeMasksNestedCustomerPayload() {
        DataMaskingPolicyEngine masking = ValidationPolicyKit.maskingBuilder()
                .rule("customer.email", MaskingStrategy.EMAIL_MASK)
                .rule("customer.phone", MaskingStrategy.PHONE_MASK)
                .rule(MaskingRule.partialKeepEnds("customer.card", 4, 4))
                .rule("secretKey", MaskingStrategy.REDACT)
                .build();

        Map<String, Object> payload = Map.of(
                "customer", Map.of(
                        "email", "jdoe@acme.com",
                        "phone", "010-2222-8888",
                        "card", "4532-1111-2222-9999"
                ),
                "secretKey", "sk_live_abc123"
        );

        Map<String, Object> masked = ValidationPolicyKit.maskData(masking, payload);
        @SuppressWarnings("unchecked")
        Map<String, Object> customer = (Map<String, Object>) masked.get("customer");
        assertEquals("j***@acme.com", customer.get("email"));
        assertEquals("010-****-8888", customer.get("phone"));
        assertEquals("4532***********9999", customer.get("card"));
        assertEquals("[REDACTED]", masked.get("secretKey"));
    }

    @Test
    void crlfGuardFacadeBlocksAndSanitizesHeaderInjection() {
        String malicious = "/dashboard%0d%0aSet-Cookie: session=evil";
        assertFalse(ValidationPolicyKit.isHeaderSafe(malicious));
        assertEquals(2, ValidationPolicyKit.inspectHeader(malicious).findings().size());
        assertThrows(CrlfInjectionException.class,
                () -> ValidationPolicyKit.requireSafeHeader("Location", malicious));

        String clean = ValidationPolicyKit.sanitizeHeader(malicious);
        assertTrue(ValidationPolicyKit.isHeaderSafe(clean));
        assertEquals(clean, ValidationPolicyKit.requireSafeHeader("Location", clean));
    }

    @Test
    void endToEndApiGatewaySecurityPipeline() {
        // 1. Verify incoming headers against CRLF splitting
        Map<String, String> headers = ValidationPolicyKit.validateHeaders(Map.of(
                "X-Client-Version", "2.3.1",
                "X-Tenant-Id", "acme"
        ));

        // 2. Enforce minimum compatible client version via SemVer range
        assertTrue(ValidationPolicyKit.satisfiesSemVer(headers.get("X-Client-Version"), "^2.1.0"));

        // 3. Enforce RBAC + ABAC dual authorization
        RbacHierarchyEvaluator rbac = ValidationPolicyKit.rbacBuilder()
                .addRole("analyst", List.of(), List.of("reports:read"))
                .build();
        assertTrue(ValidationPolicyKit.isRbacAllowed(rbac, List.of("analyst"), "reports:read"));

        AbacPolicyEngine abac = ValidationPolicyKit.abacEngine(
                CombiningAlgorithm.DENY_OVERRIDES,
                List.of(AbacPolicy.permit("p-tenant", "Same tenant access",
                        AbacPredicates.subjectResourceMatch("tenant", "tenant"))));
        AbacDecision abacDecision = ValidationPolicyKit.evaluateAbac(abac, ValidationPolicyKit.abacRequest()
                .subject("tenant", headers.get("X-Tenant-Id"))
                .resource("tenant", "acme")
                .build());
        assertTrue(abacDecision.isPermitted());

        // 4. Mask PII before returning/logging response payload
        DataMaskingPolicyEngine masker = ValidationPolicyKit.maskingEngine(List.of(
                MaskingRule.of("email", MaskingStrategy.EMAIL_MASK),
                MaskingRule.of("ssn", MaskingStrategy.SHA256_HASH)
        ));
        Map<String, Object> safeResponse = ValidationPolicyKit.maskData(masker, Map.of(
                "email", "ceo@acme.com",
                "ssn", "123-45-6789"
        ));
        assertEquals("c***@acme.com", safeResponse.get("email"));
        assertEquals(64, ((String) safeResponse.get("ssn")).length());
    }

    // --- Batch 2 Integration Tests ---

    @Test
    void rebacFacadeResolvesTransitiveGroupMembershipWithCycleGuard() {
        ZanzibarRebacGraph graph = ValidationPolicyKit.rebacGraph()
                .addImpliedRelation("doc", "owner", "viewer")
                .writeTuple("doc:q4-plan", "viewer", "group:eng#member")
                .writeTuple("group:eng", "member", "team:platform#member")
                .writeTuple("team:platform", "member", "user:alice")
                .writeTuple("group:loopA", "member", "group:loopB#member")
                .writeTuple("group:loopB", "member", "group:loopA#member")
                .writeTuple("doc:secret", "viewer", "group:loopA#member");

        CheckResult allowed = ValidationPolicyKit.checkRebacWithTrace(graph, "user:alice", "viewer", "doc:q4-plan");
        assertTrue(allowed.allowed());
        assertEquals(3, allowed.resolutionPath().size());

        CheckResult cyclic = ValidationPolicyKit.checkRebacWithTrace(graph, "user:eve", "viewer", "doc:secret");
        assertFalse(cyclic.allowed());
        assertTrue(cyclic.cycleDetected());
    }

    @Test
    void aclBitmaskFacadeEvaluatesOwnerGroupPublicAndExplicitDeny() {
        ResourceAcl acl = ValidationPolicyKit.resourceAclBuilder("u-owner")
                .ownerAllow(AclPermission.ALL)
                .group("g-eng", AclPermission.READ | AclPermission.WRITE | AclPermission.SHARE)
                .groupDeny(AclPermission.SHARE)
                .publicAllow(AclPermission.READ)
                .build();

        AclPrincipal dev = AclPrincipal.of("u-dev", "g-eng");
        assertTrue(ValidationPolicyKit.isAclAllowed(acl, dev, AclPermission.READ | AclPermission.WRITE));

        AclEvaluation denied = ValidationPolicyKit.evaluateAcl(acl, dev, AclPermission.SHARE);
        assertFalse(denied.allowed());
        assertEquals(AclPermission.SHARE, denied.missingMask());
        assertEquals(AclPermission.READ | AclPermission.WRITE, ValidationPolicyKit.effectiveAclMask(acl, dev));
    }

    @Test
    void decisionTableFacadeSupportsPriorityAndCollectHitPolicies() {
        DecisionTableEngine pricing = ValidationPolicyKit.decisionTableBuilder(HitPolicy.PRIORITY)
                .rule("std", 10, Map.of("region", ColumnPredicate.in("US", "KR")), Map.of("fee", 5.0))
                .rule("vip", 100, Map.of("tier", ColumnPredicate.eq("VIP"), "amount", ColumnPredicate.gt(100)), Map.of("fee", 0.0))
                .build();

        DecisionResult result = ValidationPolicyKit.evaluateDecisionTable(
                pricing, Map.of("region", "KR", "tier", "VIP", "amount", 250));
        assertTrue(result.matched());
        assertEquals(List.of("vip"), result.matchedRuleIds());
        assertEquals(0.0, result.output().get("fee"));
    }

    @Test
    void forwardChainingRuleEngineFacadeConvergesMultiPassFacts() {
        ForwardChainingRuleEngine engine = ValidationPolicyKit.ruleEngineBuilder()
                .mode(ExecutionMode.MULTI_PASS_CONVERGENCE)
                .rule("r-grant-vip-perk", 100,
                        ctx -> "VIP".equals(ctx.get("segment")) && !ctx.contains("freeShipping"),
                        ctx -> ctx.set("freeShipping", true))
                .rule("r-segment", 50,
                        ctx -> ctx.getDouble("ltv", 0) >= 5000 && !ctx.contains("segment"),
                        ctx -> ctx.set("segment", "VIP"))
                .build();

        RuleExecutionReport report = ValidationPolicyKit.executeRules(engine, Map.of("ltv", 8200));
        assertTrue(report.converged());
        assertEquals(List.of("r-segment", "r-grant-vip-perk"), report.firedRuleIds());
        assertEquals(true, report.finalFacts().get("freeShipping"));
    }

    @Test
    void specificationDslFacadeExplainsCompositeDomainValidation() {
        record Order(double total, boolean verified, boolean sanctioned) {
        }

        Specification<Order> minTotal = ValidationPolicyKit.spec(
                "MinTotal", o -> o.total() >= 50,
                o -> "total ok", o -> "total " + o.total() + " < 50");
        Specification<Order> verified = ValidationPolicyKit.spec("Verified", Order::verified);
        Specification<Order> notSanctioned = ValidationPolicyKit.spec("Sanctioned", Order::sanctioned)
                .not("NotSanctioned");

        Specification<Order> checkoutPolicy = minTotal.and("CheckoutPolicy", verified).and("FullPolicy", notSanctioned);

        EvaluationNode pass = ValidationPolicyKit.explainSpec(checkoutPolicy, new Order(120, true, false));
        assertTrue(pass.satisfied());

        EvaluationNode fail = ValidationPolicyKit.explainSpec(checkoutPolicy, new Order(20, false, true));
        assertFalse(fail.satisfied());
        assertEquals(3, fail.unsatisfiedReasons().size());
    }

    @Test
    void endToEndBatch2AuthorizationAndDecisionWorkflow() {
        // 1. ReBAC graph verifies document access via team membership
        ZanzibarRebacGraph rebac = ValidationPolicyKit.rebacGraph()
                .writeTuple("doc:loan-101", "reviewer", "group:underwriters#member")
                .writeTuple("group:underwriters", "member", "user:sara");
        assertTrue(ValidationPolicyKit.checkRebac(rebac, "user:sara", "reviewer", "doc:loan-101"));

        // 2. Bitmask ACL confirms WRITE permission on the resource without explicit deny
        ResourceAcl acl = ValidationPolicyKit.resourceAclBuilder("user:owner")
                .group("underwriters", AclPermission.READ | AclPermission.WRITE)
                .build();
        assertTrue(ValidationPolicyKit.isAclAllowed(
                acl, AclPrincipal.of("user:sara", "underwriters"), AclPermission.WRITE));

        // 3. Decision Table determines base risk tier
        DecisionTableEngine riskTable = ValidationPolicyKit.decisionTableBuilder(HitPolicy.FIRST)
                .rule("prime", Map.of("creditScore", ColumnPredicate.between(720, 850)), Map.of("risk", "LOW"))
                .rule("fallback", Map.of("creditScore", ColumnPredicate.any()), Map.of("risk", "HIGH"))
                .build();
        DecisionResult riskDecision = ValidationPolicyKit.evaluateDecisionTable(riskTable, Map.of("creditScore", 760));
        assertEquals("LOW", riskDecision.output().get("risk"));

        // 4. Forward-chaining rule engine derives final approval rate
        ForwardChainingRuleEngine approvalEngine = ValidationPolicyKit.ruleEngineBuilder()
                .mode(ExecutionMode.MULTI_PASS_CONVERGENCE)
                .fireOnceRule("r-rate", 10,
                        ctx -> "LOW".equals(ctx.get("risk")),
                        ctx -> ctx.set("apr", 4.25))
                .build();
        RuleExecutionReport ruleReport = ValidationPolicyKit.executeRules(
                approvalEngine, Map.of("risk", riskDecision.output().get("risk")));
        assertEquals(4.25, ruleReport.finalFacts().get("apr"));

        // 5. Specification DSL verifies final offer invariants with explanation
        Specification<Map<String, Object>> offerSpec = ValidationPolicyKit.spec(
                "ValidApr", m -> ((Number) m.get("apr")).doubleValue() <= 5.0);
        assertTrue(ValidationPolicyKit.explainSpec(offerSpec, ruleReport.finalFacts()).satisfied());
    }

    // --- Batch 3 Integration Tests ---

    @Test
    void fluentObjectValidatorFacadeCollectsMultiFieldAndNestedErrors() {
        record Contact(String phone) {
        }
        record Member(String name, int age, Contact contact) {
        }

        FluentValidator<Contact> contactValidator = ValidationPolicyKit.<Contact>fluentValidatorBuilder()
                .notBlank("phone", Contact::phone, "Phone required")
                .build();

        FluentValidator<Member> memberValidator = ValidationPolicyKit.<Member>fluentValidatorBuilder(ValidationMode.COLLECT_ALL)
                .notBlank("name", Member::name, "Name required")
                .range("age", Member::age, 18, 120, "Must be adult")
                .nested("contact", Member::contact, contactValidator)
                .build();

        ValidationResult result = ValidationPolicyKit.validateObject(memberValidator, new Member("", 15, new Contact("")));
        assertFalse(result.isValid());
        assertEquals(3, result.errorCount());
        assertEquals(1, result.violationsForField("contact.phone").size());
    }

    @Test
    void crossFieldInvariantGuardFacadeChecksDateOrderingPasswordAndSums() {
        record Booking(LocalDate checkIn, LocalDate checkOut, String password, String confirm, double cardPct, double pointPct) {
        }

        CrossFieldInvariantGuard<Booking> guard = ValidationPolicyKit.<Booking>invariantGuardBuilder()
                .ordered("stayDates", "checkIn", Booking::checkIn, "checkOut", Booking::checkOut, false, "checkIn < checkOut")
                .equalFields("pwMatch", "password", Booking::password, "confirm", Booking::confirm, "Passwords must match")
                .sumEquals("paySplit", List.of("cardPct", "pointPct"),
                        b -> List.of(b.cardPct(), b.pointPct()),
                        BigDecimal.valueOf(100), new BigDecimal("0.01"), "Payment split must sum to 100")
                .build();

        InvariantResult ok = ValidationPolicyKit.evaluateInvariants(guard,
                new Booking(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 3), "pw1!", "pw1!", 80, 20));
        assertTrue(ok.isValid());

        InvariantResult bad = ValidationPolicyKit.evaluateInvariants(guard,
                new Booking(LocalDate.of(2026, 5, 5), LocalDate.of(2026, 5, 3), "pw1!", "pw2!", 70, 20));
        assertEquals(3, bad.violationCount());
    }

    @Test
    void koreanPostalAddressFacadeValidatesNormalizesAndMatchesRegion() {
        assertEquals(Optional.of(KoreanRegion.SEOUL), ValidationPolicyKit.lookupKoreanRegion("06236"));
        assertTrue(ValidationPolicyKit.validateKoreanPostalCode("63644").valid());

        AddressValidationResult result = ValidationPolicyKit.validateKoreanAddress("06236", "서울시  강남구 테헤란로 152 - 1");
        assertTrue(result.valid());
        assertEquals(AddressType.ROAD_NAME, result.addressType());
        assertEquals("서울특별시 강남구 테헤란로 152-1", result.normalizedAddress());

        AddressValidationResult mismatch = ValidationPolicyKit.validateKoreanAddress("48058", "서울시 강남구 테헤란로 152");
        assertFalse(mismatch.valid());
    }

    @Test
    void koreanVehiclePlateFacadeValidatesNewRentalAndCommercialPlates() {
        VehiclePlateResult rental = ValidationPolicyKit.validateKoreanVehiclePlate(" 145 허 7890 ");
        assertTrue(rental.valid());
        assertEquals("145허7890", rental.normalizedPlate());
        assertEquals(PlateFormat.NEW_8_CHAR, rental.format());
        assertEquals(UsageType.RENTAL, rental.usageType());
        assertTrue(rental.evEligible());

        assertTrue(ValidationPolicyKit.isValidKoreanVehiclePlate("서울34바5678"));
        assertFalse(ValidationPolicyKit.isValidKoreanVehiclePlate("123카4567"));
    }

    @Test
    void koreanPassportAndDriverLicenseFacadeValidatesAndMasksPii() {
        PassportValidationResult passport = ValidationPolicyKit.validateKoreanPassport("M123A4567");
        assertTrue(passport.valid());
        assertEquals(PassportType.ORDINARY, passport.type());
        assertTrue(passport.nextGenFormat());
        assertEquals("M12******", ValidationPolicyKit.maskKoreanPassport("M123A4567", KoreanIdMaskingStyle.STANDARD));

        DriverLicenseValidationResult license = ValidationPolicyKit.validateKoreanDriverLicense("서울-23-123456-01");
        assertTrue(license.valid());
        assertEquals("11-23-123456-01", license.normalized());
        assertEquals("11-23-******-**", ValidationPolicyKit.maskKoreanDriverLicense("서울-23-123456-01", KoreanIdMaskingStyle.STANDARD));
    }

    @Test
    void endToEndKoreanMobilityOnboardingValidationWorkflow() {
        record DriverOnboarding(
                String name,
                String postalCode,
                String address,
                String plateNumber,
                String driverLicense,
                LocalDate contractStart,
                LocalDate contractEnd) {
        }

        FluentValidator<DriverOnboarding> fieldValidator = ValidationPolicyKit.<DriverOnboarding>fluentValidatorBuilder()
                .notBlank("name", DriverOnboarding::name, "Driver name required")
                .rule("address", d -> ValidationPolicyKit.validateKoreanAddress(d.postalCode(), d.address()).valid(),
                        Boolean::booleanValue, "INVALID_KR_ADDRESS", "Invalid Korean address or postal mismatch")
                .rule("plateNumber", DriverOnboarding::plateNumber,
                        ValidationPolicyKit::isValidKoreanVehiclePlate, "INVALID_PLATE", "Invalid KR vehicle plate")
                .rule("driverLicense", d -> ValidationPolicyKit.validateKoreanDriverLicense(d.driverLicense()).valid(),
                        Boolean::booleanValue, "INVALID_LICENSE", "Invalid KR driver license")
                .build();

        CrossFieldInvariantGuard<DriverOnboarding> invariantGuard = ValidationPolicyKit.<DriverOnboarding>invariantGuardBuilder()
                .ordered("contractPeriod", "contractStart", DriverOnboarding::contractStart,
                        "contractEnd", DriverOnboarding::contractEnd, false, "contractStart must precede contractEnd")
                .build();

        DriverOnboarding validDriver = new DriverOnboarding(
                "김민수", "06236", "서울시 강남구 테헤란로 152", "123허4568", "서울-23-123456-01",
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)
        );

        assertTrue(ValidationPolicyKit.validateObject(fieldValidator, validDriver).isValid());
        assertTrue(ValidationPolicyKit.evaluateInvariants(invariantGuard, validDriver).isValid());
        assertEquals("11-**-****56-**",
                ValidationPolicyKit.maskKoreanDriverLicense(validDriver.driverLicense(), KoreanIdMaskingStyle.KEEP_ENDS));
    }

    @Test
    void batch4GlobalIdentifierValidatorsViaFacade() {
        assertTrue(ValidationPolicyKit.isValidVin("1HGCM82633A004352"));
        assertTrue(ValidationPolicyKit.isValidImei("490154203237518"));
        assertTrue(ValidationPolicyKit.isValidIsin("KR7005930003"));
        assertTrue(ValidationPolicyKit.isValidCusip("037833100"));
        assertTrue(ValidationPolicyKit.isValidSedol("0263494"));
        assertTrue(ValidationPolicyKit.isValidGtinBarcode("4006381333931"));
        assertTrue(ValidationPolicyKit.isValidOrcid("0000-0002-1825-0097"));
        assertTrue(ValidationPolicyKit.isValidIssn("0378-5955"));
        assertTrue(ValidationPolicyKit.isValidDoi("10.1000/182"));
    }

    @Test
    void batch5ValidationSkillsViaFacade() {
        assertEquals(Optional.of("KOR"), ValidationPolicyKit.countryToAlpha3("KR"));
        assertEquals("ko-KR", ValidationPolicyKit.parseBcp47Language("ko_KR").orElseThrow().canonicalTag());
        assertEquals("+821012345678", ValidationPolicyKit.normalizeE164Phone("010-1234-5678", "82"));
        assertTrue(ValidationPolicyKit.isSpdxSatisfied("MIT OR Apache-2.0", java.util.Set.of("MIT")));
        assertEquals("<b>hi</b>", ValidationPolicyKit.sanitizeHtmlBasic("<b>hi</b><script>x()</script>"));
    }

    @Test
    void batch6ValidationSkillsViaFacade() {
        assertFalse(ValidationPolicyKit.inspectCss("background: url(javascript:alert(1))").safe());

        byte[] png = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        assertTrue(ValidationPolicyKit.matchesFileMagicMime(png, "image/png"));

        byte[] gif = {'G', 'I', 'F', '8', '9', 'a', 0x64, 0x00, 0x64, 0x00};
        assertTrue(ValidationPolicyKit.checkImageBomb(gif, 500, 500, 250_000).safe());

        assertTrue(ValidationPolicyKit.satisfiesKAnonymity(
                List.of(Map.of("zip", "062**"), Map.of("zip", "062**")), List.of("zip"), 2));

        var dp = ValidationPolicyKit.newDifferentialPrivacy(1.0, new java.util.Random(1L));
        assertTrue(Double.isFinite(dp.addLaplaceNoise(10.0, 1.0, 0.5)));
    }

    @Test
    void batch7ValidationSkillsViaFacade() {
        var ledger = ValidationPolicyKit.newGdprConsentLedger();
        ledger.grant("u1", "marketing", 2, java.time.Instant.now());
        assertTrue(ledger.hasValidConsent("u1", "marketing", 2));

        var dq = ValidationPolicyKit.checkDataQuality(
                List.of(Map.of("id", 1)),
                List.of(new com.msp.val.dqcheck.DataQualityCompletenessChecker.ColumnRule("id", 1.0, true, 1.0, 10.0)));
        assertTrue(dq.get(0).passed());

        assertTrue(ValidationPolicyKit.detectSchemaDrift(
                Map.of("id", new com.msp.val.schemadrift.SchemaDriftFieldDetector.FieldSpec(
                        com.msp.val.schemadrift.SchemaDriftFieldDetector.FieldType.NUMBER, true)),
                Map.of("id", 1)).isEmpty());

        var ep = ValidationPolicyKit.newEnumAliasParser(java.time.DayOfWeek.class).alias(java.time.DayOfWeek.MONDAY, "mon");
        assertEquals(Optional.of(java.time.DayOfWeek.MONDAY), ep.parse("MON"));

        assertFalse(ValidationPolicyKit.evaluateCronSafety("* * * * * *", 60, true).allowed());
        assertTrue(ValidationPolicyKit.evaluateCronSafety("*/5 * * * *", 300, false).allowed());
    }

    @Test
    void batch8ValidationSkillsViaFacade() {
        var ent = ValidationPolicyKit.newQuotaEntitlementEngine().registerPlan(
                new com.msp.val.entitlement.QuotaPlanEntitlementEngine.PlanSpec("PRO", java.util.Set.of("sso"), Map.of("api", 100L)));
        assertTrue(ent.hasFeature("PRO", "sso"));
        assertTrue(ent.checkQuota("PRO", "api", 50, 10).allowed());

        assertTrue(ValidationPolicyKit.evaluateAgeGate(LocalDate.of(2000, 1, 1), LocalDate.of(2026, 1, 1), "KR").isAdult());
        assertTrue(ValidationPolicyKit.newProfanityShield(java.util.Set.of("spam")).containsBlockedTerm("$p@m"));
        assertTrue(ValidationPolicyKit.isDisposableEmail("u@mailinator.com"));
        assertFalse(ValidationPolicyKit.checkKeyboardPasswordPattern("myQwerty!", 4).safe());
    }

    @Test
    void batch9ValidationSkillsViaFacade() {
        assertTrue(ValidationPolicyKit.validateJsonPayloadContract(
                Map.of("id", "A1"),
                List.of(com.msp.val.jsoncontract.JsonPayloadContractChecker.FieldRule.requiredString("id", "^A\\d+$"))).valid());

        assertTrue(ValidationPolicyKit.assessBotRisk(
                new com.msp.val.botscore.RateAbuseBotHeuristics.RequestSignal("curl/8.0", Map.of(), 5), 50).likelyBot());

        var dup = ValidationPolicyKit.newDuplicateSubmissionGuard(java.time.Clock.systemUTC(), java.time.Duration.ofSeconds(10));
        assertTrue(dup.tryAcquire("u1", "pay", "p"));
        assertFalse(dup.tryAcquire("u1", "pay", "p"));

        assertFalse(ValidationPolicyKit.scanUnicodeBidiTrojan("a\u202Eb").safe());
        assertEquals("a\\2ab", ValidationPolicyKit.escapeLdapFilterValue("a*b"));
    }

    @Test
    void batch10ValidationSkillsViaFacade() {
        assertTrue(ValidationPolicyKit.allowCountriesOnly(java.util.Set.of("KR"), true).isAllowed("KR"));
        assertEquals("'bob'", ValidationPolicyKit.quoteXPathLiteral("bob"));
        assertEquals("'=1+1", ValidationPolicyKit.neutralizeCsvFormula("=1+1"));
        assertFalse(ValidationPolicyKit.isSafeRedirectTarget("//evil.com", java.util.Set.of("a.com")));
        var opa = ValidationPolicyKit.newPolicyAsCodeEvaluator()
                .addRule(new com.msp.val.opalite.PolicyAsCodeEvaluatorLite.Rule("a",
                        com.msp.val.opalite.PolicyAsCodeEvaluatorLite.Effect.ALLOW, "READ", "/ok", Map.of()));
        assertTrue(opa.evaluate("READ", "/ok/1", Map.of()).allowed());
    }
}
