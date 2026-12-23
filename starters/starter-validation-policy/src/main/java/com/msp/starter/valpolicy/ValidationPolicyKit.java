package com.msp.starter.valpolicy;

import com.msp.val.abac.AbacDecision;
import com.msp.val.abac.AbacPolicy;
import com.msp.val.abac.AbacPolicyEngine;
import com.msp.val.abac.AbacRequest;
import com.msp.val.abac.CombiningAlgorithm;
import com.msp.val.aclbitmask.AclBitmaskResourceGuard;
import com.msp.val.aclbitmask.AclEvaluation;
import com.msp.val.aclbitmask.AclPrincipal;
import com.msp.val.aclbitmask.ResourceAcl;
import com.msp.val.crlfguard.CrlfInspectionResult;
import com.msp.val.crlfguard.HeaderCrlfInjectionGuard;
import com.msp.val.decisiontable.DecisionResult;
import com.msp.val.decisiontable.DecisionTableEngine;
import com.msp.val.decisiontable.HitPolicy;
import com.msp.val.fluent.FluentValidator;
import com.msp.val.fluent.ValidationMode;
import com.msp.val.fluent.ValidationResult;
import com.msp.val.invariant.CrossFieldInvariantGuard;
import com.msp.val.invariant.InvariantResult;
import com.msp.val.kraddress.AddressValidationResult;
import com.msp.val.kraddress.KoreanPostalAddressValidator;
import com.msp.val.kraddress.KoreanRegion;
import com.msp.val.kraddress.PostalCodeResult;
import com.msp.val.krid.DriverLicenseValidationResult;
import com.msp.val.krid.KoreanIdMaskingStyle;
import com.msp.val.krid.KoreanPassportDriverLicenseValidator;
import com.msp.val.krid.PassportValidationResult;
import com.msp.val.krplate.KoreanVehiclePlateValidator;
import com.msp.val.krplate.VehiclePlateResult;
import com.msp.val.maskpolicy.DataMaskingPolicyEngine;
import com.msp.val.maskpolicy.MaskingRule;
import com.msp.val.rbac.EffectivePermissions;
import com.msp.val.rbac.RbacDecision;
import com.msp.val.rbac.RbacHierarchyEvaluator;
import com.msp.val.rebac.CheckResult;
import com.msp.val.rebac.ZanzibarRebacGraph;
import com.msp.val.ruleengine.ForwardChainingRuleEngine;
import com.msp.val.ruleengine.RuleExecutionReport;
import com.msp.val.semverrange.SemVer;
import com.msp.val.semverrange.SemVerRangeMatcher;
import com.msp.val.specdsl.EvaluationNode;
import com.msp.val.gtin.GtinBarcodeValidator;
import com.msp.val.imei.ImeiDeviceValidator;
import com.msp.val.scholarid.ScholarlyIdValidator;
import com.msp.val.secid.SecurityIdValidator;
import com.msp.val.specdsl.Specification;
import com.msp.val.vin.VinIso3779Validator;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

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

    // --- 6. Zanzibar ReBAC Tuple Graph ---

    public static ZanzibarRebacGraph rebacGraph() {
        return new ZanzibarRebacGraph();
    }

    public static boolean checkRebac(
            ZanzibarRebacGraph graph,
            String subject,
            String relation,
            String object) {
        return graph.check(subject, relation, object);
    }

    public static CheckResult checkRebacWithTrace(
            ZanzibarRebacGraph graph,
            String subject,
            String relation,
            String object) {
        return graph.checkWithTrace(subject, relation, object);
    }

    // --- 7. POSIX/Resource Bitmask ACL Guard ---

    public static ResourceAcl.Builder resourceAclBuilder(String ownerId) {
        return ResourceAcl.builder(ownerId);
    }

    public static AclEvaluation evaluateAcl(ResourceAcl acl, AclPrincipal principal, int requiredMask) {
        return AclBitmaskResourceGuard.evaluate(acl, principal, requiredMask);
    }

    public static boolean isAclAllowed(ResourceAcl acl, AclPrincipal principal, int requiredMask) {
        return AclBitmaskResourceGuard.isAllowed(acl, principal, requiredMask);
    }

    public static int effectiveAclMask(ResourceAcl acl, AclPrincipal principal) {
        return AclBitmaskResourceGuard.effectiveMask(acl, principal);
    }

    // --- 8. DMN-Style Decision Table Engine ---

    public static DecisionTableEngine.Builder decisionTableBuilder(HitPolicy hitPolicy) {
        return DecisionTableEngine.builder(hitPolicy);
    }

    public static DecisionResult evaluateDecisionTable(DecisionTableEngine engine, Map<String, Object> inputs) {
        return engine.evaluate(inputs);
    }

    // --- 9. Forward-Chaining Business Rule Engine ---

    public static ForwardChainingRuleEngine.Builder ruleEngineBuilder() {
        return ForwardChainingRuleEngine.builder();
    }

    public static RuleExecutionReport executeRules(ForwardChainingRuleEngine engine, Map<String, Object> initialFacts) {
        return engine.execute(initialFacts);
    }

    // --- 10. Composable Specification Pattern DSL ---

    public static <T> Specification<T> spec(String name, Predicate<T> predicate) {
        return Specification.of(name, predicate);
    }

    public static <T> Specification<T> spec(
            String name,
            Predicate<T> predicate,
            Function<T, String> passReason,
            Function<T, String> failReason) {
        return Specification.of(name, predicate, passReason, failReason);
    }

    public static <T> EvaluationNode explainSpec(Specification<T> specification, T candidate) {
        return specification.explain(candidate);
    }

    // --- 11. Fluent Domain Object Validator ---

    public static <T> FluentValidator.Builder<T> fluentValidatorBuilder() {
        return FluentValidator.builder();
    }

    public static <T> FluentValidator.Builder<T> fluentValidatorBuilder(ValidationMode mode) {
        return FluentValidator.builder(mode);
    }

    public static <T> ValidationResult validateObject(FluentValidator<T> validator, T target) {
        return validator.validate(target);
    }

    // --- 12. Cross-Field Invariant Guard ---

    public static <T> CrossFieldInvariantGuard.Builder<T> invariantGuardBuilder() {
        return CrossFieldInvariantGuard.builder();
    }

    public static <T> InvariantResult evaluateInvariants(CrossFieldInvariantGuard<T> guard, T target) {
        return guard.evaluate(target);
    }

    // --- 13. Korean 5-Digit Postal Code & Address Validator ---

    public static PostalCodeResult validateKoreanPostalCode(String postalCode) {
        return KoreanPostalAddressValidator.validatePostalCode(postalCode);
    }

    public static Optional<KoreanRegion> lookupKoreanRegion(String postalCode) {
        return KoreanPostalAddressValidator.lookupRegionByPostalCode(postalCode);
    }

    public static String normalizeKoreanAddress(String rawAddress) {
        return KoreanPostalAddressValidator.normalizeAddress(rawAddress);
    }

    public static AddressValidationResult validateKoreanAddress(String rawAddress) {
        return KoreanPostalAddressValidator.validateAddress(rawAddress);
    }

    public static AddressValidationResult validateKoreanAddress(String postalCode, String rawAddress) {
        return KoreanPostalAddressValidator.validateAddressWithPostalCode(postalCode, rawAddress);
    }

    // --- 14. Korean Vehicle License Plate Validator ---

    public static VehiclePlateResult validateKoreanVehiclePlate(String rawPlate) {
        return KoreanVehiclePlateValidator.validate(rawPlate);
    }

    public static boolean isValidKoreanVehiclePlate(String rawPlate) {
        return KoreanVehiclePlateValidator.isValid(rawPlate);
    }

    public static String normalizeKoreanVehiclePlate(String rawPlate) {
        return KoreanVehiclePlateValidator.normalize(rawPlate);
    }

    // --- 15. Korean Passport & Driver's License Validator & Masker ---

    public static PassportValidationResult validateKoreanPassport(String rawPassport) {
        return KoreanPassportDriverLicenseValidator.validatePassport(rawPassport);
    }

    public static String maskKoreanPassport(String rawPassport, KoreanIdMaskingStyle style) {
        return KoreanPassportDriverLicenseValidator.maskPassport(rawPassport, style);
    }

    public static DriverLicenseValidationResult validateKoreanDriverLicense(String rawLicense) {
        return KoreanPassportDriverLicenseValidator.validateDriverLicense(rawLicense);
    }

    public static String maskKoreanDriverLicense(String rawLicense, KoreanIdMaskingStyle style) {
        return KoreanPassportDriverLicenseValidator.maskDriverLicense(rawLicense, style);
    }

    // --- 16. ISO 3779 VIN Validator (Batch 4) ---

    public static boolean isValidVin(String vin) {
        return VinIso3779Validator.isValid(vin);
    }

    // --- 17. IMEI / IMEISV Validator ---

    public static boolean isValidImei(String imei) {
        return ImeiDeviceValidator.isValidImei(imei);
    }

    // --- 18. ISIN / CUSIP / SEDOL Validator ---

    public static boolean isValidIsin(String isin) {
        return SecurityIdValidator.isValidIsin(isin);
    }

    public static boolean isValidCusip(String cusip) {
        return SecurityIdValidator.isValidCusip(cusip);
    }

    public static boolean isValidSedol(String sedol) {
        return SecurityIdValidator.isValidSedol(sedol);
    }

    // --- 19. GS1 GTIN / EAN / UPC Barcode Validator ---

    public static boolean isValidGtinBarcode(String barcode) {
        return GtinBarcodeValidator.isValid(barcode);
    }

    // --- 20. DOI / ORCID / ISSN Scholarly ID Validator ---

    public static boolean isValidOrcid(String orcid) {
        return ScholarlyIdValidator.isValidOrcid(orcid);
    }

    public static boolean isValidIssn(String issn) {
        return ScholarlyIdValidator.isValidIssn(issn);
    }

    public static boolean isValidDoi(String doi) {
        return ScholarlyIdValidator.isValidDoi(doi);
    }

    // --- 21. ISO 3166-1 Country Code Registry (Batch 5) ---

    public static Optional<String> countryToAlpha3(String alpha2) {
        return com.msp.val.iso3166.Iso3166CountryRegistry.toAlpha3(alpha2);
    }

    // --- 22. ISO 639 / BCP 47 Language Tag Validator (Batch 5) ---

    public static Optional<com.msp.val.bcp47.Bcp47LanguageValidator.ParsedTag> parseBcp47Language(String tag) {
        return com.msp.val.bcp47.Bcp47LanguageValidator.parse(tag);
    }

    // --- 23. ITU-T E.164 International Phone Normalizer (Batch 5) ---

    public static String normalizeE164Phone(String raw, String defaultCountryCallingCode) {
        return com.msp.val.e164.E164PhoneNormalizer.normalize(raw, defaultCountryCallingCode);
    }

    // --- 24. SPDX License Expression Evaluator (Batch 5) ---

    public static boolean isSpdxSatisfied(String spdxExpression, java.util.Set<String> allowedLicenses) {
        return com.msp.val.spdx.SpdxExpressionEvaluator.isSatisfiedBy(spdxExpression, allowedLicenses);
    }

    // --- 25. XSS HTML Whitelist Sanitizer (Batch 5) ---

    public static String sanitizeHtmlBasic(String html) {
        return com.msp.val.xss.HtmlWhitelistSanitizer.basicFormatting().sanitize(html);
    }

    // --- 26. CSS URL Protocol Guard (Batch 6) ---

    public static com.msp.val.cssguard.CssUrlProtocolGuard.InspectionResult inspectCss(String css) {
        return com.msp.val.cssguard.CssUrlProtocolGuard.inspect(css);
    }

    // --- 27. File Magic MIME Verifier (Batch 6) ---

    public static boolean matchesFileMagicMime(byte[] header, String declaredMime) {
        return com.msp.val.filemagic.FileMagicMimeVerifier.matchesDeclaredMime(header, declaredMime);
    }

    // --- 28. Image Dimension Bomb Guard (Batch 6) ---

    public static com.msp.val.imagebomb.ImageDimensionBombGuard.GuardDecision checkImageBomb(
            byte[] header, int maxWidth, int maxHeight, long maxPixels) {
        return com.msp.val.imagebomb.ImageDimensionBombGuard.evaluate(header, maxWidth, maxHeight, maxPixels);
    }

    // --- 29. k-Anonymity Generalizer (Batch 6) ---

    public static boolean satisfiesKAnonymity(
            List<Map<String, String>> records, List<String> quasiIdentifiers, int k) {
        return com.msp.val.kanon.KAnonymityGeneralizer.satisfiesKAnonymity(records, quasiIdentifiers, k);
    }

    // --- 30. Differential Privacy Laplace Mechanism (Batch 6) ---

    public static com.msp.val.diffpriv.DifferentialPrivacyLaplace newDifferentialPrivacy(
            double epsilonBudget, java.util.Random random) {
        return new com.msp.val.diffpriv.DifferentialPrivacyLaplace(epsilonBudget, random);
    }

    // --- 31. GDPR Consent Audit Ledger (Batch 7) ---

    public static com.msp.val.gdprconsent.GdprConsentAuditLedger newGdprConsentLedger() {
        return new com.msp.val.gdprconsent.GdprConsentAuditLedger();
    }

    // --- 32. Data Quality Completeness Checker (Batch 7) ---

    public static List<com.msp.val.dqcheck.DataQualityCompletenessChecker.ColumnQualityReport> checkDataQuality(
            List<Map<String, Object>> rows,
            List<com.msp.val.dqcheck.DataQualityCompletenessChecker.ColumnRule> rules) {
        return com.msp.val.dqcheck.DataQualityCompletenessChecker.evaluate(rows, rules);
    }

    // --- 33. Schema Drift Field Detector (Batch 7) ---

    public static List<com.msp.val.schemadrift.SchemaDriftFieldDetector.DriftFinding> detectSchemaDrift(
            Map<String, com.msp.val.schemadrift.SchemaDriftFieldDetector.FieldSpec> expectedSchema,
            Map<String, ?> payload) {
        return com.msp.val.schemadrift.SchemaDriftFieldDetector.detect(expectedSchema, payload);
    }

    // --- 34. Lenient Enum Alias Parser (Batch 7) ---

    public static <E extends Enum<E>> com.msp.val.enumalias.EnumAliasLenientParser<E> newEnumAliasParser(Class<E> enumType) {
        return new com.msp.val.enumalias.EnumAliasLenientParser<>(enumType);
    }

    // --- 35. Cron Policy Safety Guard (Batch 7) ---

    public static com.msp.val.cronguard.CronPolicySafetyGuard.PolicyResult evaluateCronSafety(
            String cronExpression, int minIntervalSeconds, boolean allowSecondsField) {
        return com.msp.val.cronguard.CronPolicySafetyGuard.evaluate(cronExpression, minIntervalSeconds, allowSecondsField);
    }

    // --- 36–40. Batch 8 Expansion ---

    public static com.msp.val.entitlement.QuotaPlanEntitlementEngine newQuotaEntitlementEngine() {
        return new com.msp.val.entitlement.QuotaPlanEntitlementEngine();
    }

    public static com.msp.val.agegate.AgeGateJurisdictionEvaluator.AgeGateResult evaluateAgeGate(
            java.time.LocalDate birthDate, java.time.LocalDate referenceDate, String countryCode) {
        return com.msp.val.agegate.AgeGateJurisdictionEvaluator.evaluate(birthDate, referenceDate, countryCode);
    }

    public static com.msp.val.homoglyph.ProfanityHomoglyphShield newProfanityShield(java.util.Set<String> bannedTerms) {
        return new com.msp.val.homoglyph.ProfanityHomoglyphShield(bannedTerms);
    }

    public static boolean isDisposableEmail(String emailOrDomain) {
        return com.msp.val.disposablemail.DisposableEmailDomainGuard.withDefaults().isDisposable(emailOrDomain);
    }

    public static com.msp.val.pwdpattern.KeyboardPatternPasswordGuard.CheckResult checkKeyboardPasswordPattern(
            String password, int minSequenceLen) {
        return com.msp.val.pwdpattern.KeyboardPatternPasswordGuard.check(password, minSequenceLen);
    }

    // --- 41–45. Batch 9 Expansion ---

    public static com.msp.val.jsoncontract.JsonPayloadContractChecker.ContractReport validateJsonPayloadContract(
            Map<String, Object> payload,
            List<com.msp.val.jsoncontract.JsonPayloadContractChecker.FieldRule> rules) {
        return com.msp.val.jsoncontract.JsonPayloadContractChecker.validate(payload, rules);
    }

    public static com.msp.val.botscore.RateAbuseBotHeuristics.BotRiskAssessment assessBotRisk(
            com.msp.val.botscore.RateAbuseBotHeuristics.RequestSignal signal, int threshold) {
        return com.msp.val.botscore.RateAbuseBotHeuristics.assess(signal, threshold);
    }

    public static com.msp.val.dupsubmit.DuplicateSubmissionGuard newDuplicateSubmissionGuard(
            java.time.Clock clock, java.time.Duration window) {
        return new com.msp.val.dupsubmit.DuplicateSubmissionGuard(clock, window);
    }

    public static com.msp.val.bidiguard.UnicodeBidiTrojanGuard.ScanResult scanUnicodeBidiTrojan(String text) {
        return com.msp.val.bidiguard.UnicodeBidiTrojanGuard.scan(text);
    }

    public static String escapeLdapFilterValue(String raw) {
        return com.msp.val.ldapescape.LdapFilterDnEscaper.escapeFilterValue(raw);
    }

    public static String escapeLdapDnValue(String raw) {
        return com.msp.val.ldapescape.LdapFilterDnEscaper.escapeDnValue(raw);
    }

    // --- 46–50. Batch 10 Expansion ---

    public static com.msp.val.ipgeopolicy.IpCountryGeofencePolicy allowCountriesOnly(
            java.util.Set<String> countries, boolean denyUnknown) {
        return com.msp.val.ipgeopolicy.IpCountryGeofencePolicy.allowOnly(countries, denyUnknown);
    }

    public static String quoteXPathLiteral(String input) {
        return com.msp.val.xpathguard.XPathInjectionSanitizer.quoteLiteral(input);
    }

    public static String neutralizeCsvFormula(String cell) {
        return com.msp.val.csvformula.CsvFormulaInjectionGuard.neutralize(cell);
    }

    public static boolean isSafeRedirectTarget(String target, java.util.Set<String> allowedHosts) {
        return com.msp.val.openredirect.OpenRedirectTargetGuard.isSafeRedirect(target, allowedHosts);
    }

    public static com.msp.val.opalite.PolicyAsCodeEvaluatorLite newPolicyAsCodeEvaluator() {
        return new com.msp.val.opalite.PolicyAsCodeEvaluatorLite();
    }
}
