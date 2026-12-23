# 🛡️ starter-validation-policy

> **Validation, Rule Engine, ABAC/RBAC/ReBAC Policy, Data Masking & Korean Domain Validation Starter Bundle**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose authorization, rule engine, domain validation, Korean compliance, and masking modules behind the unified `ValidationPolicyKit` facade.

## Included Modules (Batch 1 + Batch 2 + Batch 3)
- `skill-val-rbac-hierarchy-evaluator` (`com.msp.val.rbac`) — Hierarchical RBAC evaluator with transitive role inheritance, cycle protection, wildcard permissions (`orders:*`, `orders:*:read`, `*`), explicit deny precedence, and effective permission resolution
- `skill-val-abac-policy-engine` (`com.msp.val.abac`) — Attribute-Based Access Control (ABAC) Policy Decision Point (PDP) evaluating subject/resource/action/environment predicates with `DENY_OVERRIDES`, `PERMIT_OVERRIDES`, and `FIRST_APPLICABLE` combining algorithms
- `skill-val-semver-range-npm-matcher` (`com.msp.val.semverrange`) — NPM/Maven-style SemVer range matcher supporting `^1.2.3`, `~1.2.3`, `>=1.0.0 <2.0.0`, `1.2.x`, `*`, hyphen ranges, `||` OR unions, and `maxSatisfying(versions, range)`
- `skill-val-data-masking-policy-engine` (`com.msp.val.maskpolicy`) — Declarative field-level data masking policy engine supporting `PARTIAL_KEEP_ENDS`, `EMAIL_MASK`, `PHONE_MASK`, `SHA256_HASH`, `REDACT`, and `NULLIFY` over nested Maps and Lists
- `skill-val-header-crlf-injection-guard` (`com.msp.val.crlfguard`) — HTTP response-splitting & CRLF injection guard detecting raw `\r`/`\n`, URL-encoded `%0d`/`%0a`, and Unicode line separators (`\u2028`, `\u2029`) with strict validation and fixed-point sanitization
- `skill-val-rebac-zanzibar-graph-lite` (`com.msp.val.rebac`) — Google Zanzibar-style ReBAC tuple graph (`writeTuple`, `check`, `checkWithTrace`, `listObjects`) with transitive userset/group expansion, relation implications, wildcard subjects, and cycle guard
- `skill-val-acl-bitmask-resource-guard` (`com.msp.val.aclbitmask`) — POSIX/resource bitmask ACL guard (`READ=1`, `WRITE=2`, `DELETE=4`, `ADMIN=8`, `SHARE=16`) evaluating owner, group, public, and per-principal scopes with explicit deny precedence
- `skill-val-decision-table-engine` (`com.msp.val.decisiontable`) — DMN-style Decision Table engine supporting `FIRST`, `UNIQUE`, `PRIORITY`, and `COLLECT` hit policies over multi-column predicates (`eq`, `in`, `between`, `gt`, `lt`, `any`)
- `skill-val-forward-chaining-rule-lite` (`com.msp.val.ruleengine`) — Declarative When-Then forward-chaining business rule engine with descending salience ordering, `STOP_ON_FIRST_MATCH` or `MULTI_PASS_CONVERGENCE` execution, and max-iteration loop guard
- `skill-val-specification-pattern-dsl` (`com.msp.val.specdsl`) — Composable domain `Specification<T>` DSL (`and`, `or`, `not`, `allOf`, `anyOf`) with structured explanation trees (`explain(candidate)`, `unsatisfiedReasons()`, `formatTree()`)
- `skill-val-fluent-object-validator` (`com.msp.val.fluent`) — Type-safe fluent `FluentValidator<T>` collecting multi-field violations with field path, error code, message, conditional `.when(...)`, nested object/collection composition, and `COLLECT_ALL`/`FAIL_FAST` modes
- `skill-val-cross-field-invariant-guard` (`com.msp.val.invariant`) — Declarative cross-field invariant guard validating date/number ordering, field equality/inequality, mutual exclusion (`xor`), conditional requirement (`requiredIf`), and numeric sum/percentage constraints
- `skill-val-kr-postal-address-validator` (`com.msp.val.kraddress`) — South Korean 5-digit postal code (`01000`–`63644`) validator with 17-region lookup, road-name (도로명) & jibun (지번) structural validation, and whitespace/abbreviation normalization
- `skill-val-kr-vehicle-plate-validator` (`com.msp.val.krplate`) — South Korean 7-char old & 8-char new license plate validator supporting regional prefix plates, commercial/rental Hangul usage codes (`아/바/사/자/배`, `허/하/호`), diplomatic plates, and EV blue-plate eligibility
- `skill-val-kr-passport-driver-license` (`com.msp.val.krid`) — South Korean passport (`M/S/R/G/D` + 8 digits & next-gen `M123A4567`) and driver's license (`지역코드/시도명-YY-XXXXXX-XX`) validator with configurable PII masking (`STANDARD`, `STRICT`, `KEEP_ENDS`)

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

// --- Batch 2 Skills ---

// 6. Google Zanzibar-style ReBAC Tuple Graph
ZanzibarRebacGraph rebac = ValidationPolicyKit.rebacGraph()
        .addImpliedRelation("doc", "owner", "viewer")
        .writeTuple("doc:roadmap", "viewer", "group:eng#member")
        .writeTuple("group:eng", "member", "user:alice");
boolean canView = ValidationPolicyKit.checkRebac(rebac, "user:alice", "viewer", "doc:roadmap"); // true

// 7. POSIX/Resource Bitmask ACL Guard
ResourceAcl acl = ValidationPolicyKit.resourceAclBuilder("u-owner")
        .ownerAllow(AclPermission.ALL)
        .group("g-eng", AclPermission.READ | AclPermission.WRITE | AclPermission.SHARE)
        .groupDeny(AclPermission.SHARE)
        .publicAllow(AclPermission.READ)
        .build();
boolean canWrite = ValidationPolicyKit.isAclAllowed(acl, AclPrincipal.of("u-dev", "g-eng"), AclPermission.WRITE); // true
boolean canShare = ValidationPolicyKit.isAclAllowed(acl, AclPrincipal.of("u-dev", "g-eng"), AclPermission.SHARE); // false (explicit deny)

// 8. DMN-Style Decision Table Engine
DecisionTableEngine pricing = ValidationPolicyKit.decisionTableBuilder(HitPolicy.PRIORITY)
        .rule("std", 10, Map.of("region", ColumnPredicate.in("US", "KR")), Map.of("fee", 5.0))
        .rule("vip", 100, Map.of("tier", ColumnPredicate.eq("VIP"), "amount", ColumnPredicate.gt(100)), Map.of("fee", 0.0))
        .build();
DecisionResult feeResult = ValidationPolicyKit.evaluateDecisionTable(
        pricing, Map.of("region", "KR", "tier", "VIP", "amount", 250)); // fee=0.0

// 9. Forward-Chaining Business Rule Engine
ForwardChainingRuleEngine ruleEngine = ValidationPolicyKit.ruleEngineBuilder()
        .mode(ExecutionMode.MULTI_PASS_CONVERGENCE)
        .rule("r-perk", 100, ctx -> "VIP".equals(ctx.get("segment")) && !ctx.contains("freeShipping"), ctx -> ctx.set("freeShipping", true))
        .rule("r-seg", 50, ctx -> ctx.getDouble("ltv", 0) >= 5000 && !ctx.contains("segment"), ctx -> ctx.set("segment", "VIP"))
        .build();
RuleExecutionReport ruleReport = ValidationPolicyKit.executeRules(ruleEngine, Map.of("ltv", 8200));

// 10. Composable Specification Pattern DSL
Specification<Integer> adult = ValidationPolicyKit.spec("Adult", age -> age >= 18, a -> "ok", a -> "age " + a + " < 18");
Specification<Integer> under65 = ValidationPolicyKit.spec("Under65", age -> age < 65);
EvaluationNode explanation = ValidationPolicyKit.explainSpec(adult.and("WorkingAge", under65), 16);
// explanation.unsatisfiedReasons() -> ["age 16 < 18"]

// --- Batch 3 Skills ---

// 11. Fluent Domain Object Validator (COLLECT_ALL / FAIL_FAST + nested composition)
FluentValidator<OrderForm> formValidator = ValidationPolicyKit.<OrderForm>fluentValidatorBuilder(ValidationMode.COLLECT_ALL)
        .notBlank("customerName", OrderForm::customerName, "Customer name required")
        .when(OrderForm::corporate, b -> b.notBlank("taxId", OrderForm::taxId, "Tax ID required"))
        .nested("shipping", OrderForm::shipping, addressValidator)
        .build();
ValidationResult formResult = ValidationPolicyKit.validateObject(formValidator, orderForm);

// 12. Cross-Field Invariant Guard (ordering, equality, xor, requiredIf, sumEquals)
CrossFieldInvariantGuard<Booking> bookingGuard = ValidationPolicyKit.<Booking>invariantGuardBuilder()
        .ordered("stayDates", "checkIn", Booking::checkIn, "checkOut", Booking::checkOut, false, "checkIn < checkOut")
        .equalFields("pwMatch", "password", Booking::password, "confirm", Booking::confirm, "Passwords must match")
        .sumEquals("paySplit", List.of("cardPct", "pointPct"), b -> List.of(b.cardPct(), b.pointPct()),
                BigDecimal.valueOf(100), new BigDecimal("0.01"), "Split must total 100%")
        .build();
InvariantResult invariantResult = ValidationPolicyKit.evaluateInvariants(bookingGuard, booking);

// 13. Korean 5-Digit Postal Code & Road-Name/Jibun Address Validator
AddressValidationResult krAddr = ValidationPolicyKit.validateKoreanAddress("06236", "서울시  강남구 테헤란로 152 - 1");
// krAddr.valid() == true, krAddr.normalizedAddress() == "서울특별시 강남구 테헤란로 152-1"

// 14. Korean Vehicle License Plate Validator
VehiclePlateResult plate = ValidationPolicyKit.validateKoreanVehiclePlate("145 허 7890");
// plate.valid() == true, plate.format() == NEW_8_CHAR, plate.usageType() == RENTAL, plate.evEligible() == true

// 15. Korean Passport & Driver's License Validator & PII Masker
PassportValidationResult passport = ValidationPolicyKit.validateKoreanPassport("M123A4567");
String maskedPassport = ValidationPolicyKit.maskKoreanPassport("M123A4567", KoreanIdMaskingStyle.STANDARD); // "M12******"
String maskedLicense = ValidationPolicyKit.maskKoreanDriverLicense("서울-23-123456-01", KoreanIdMaskingStyle.KEEP_ENDS); // "11-**-****56-**"
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-val-rbac-hierarchy-evaluator:jar
.\gradlew.bat :modules:skill-val-abac-policy-engine:jar
.\gradlew.bat :modules:skill-val-semver-range-npm-matcher:jar
.\gradlew.bat :modules:skill-val-data-masking-policy-engine:jar
.\gradlew.bat :modules:skill-val-header-crlf-injection-guard:jar
.\gradlew.bat :modules:skill-val-rebac-zanzibar-graph-lite:jar
.\gradlew.bat :modules:skill-val-acl-bitmask-resource-guard:jar
.\gradlew.bat :modules:skill-val-decision-table-engine:jar
.\gradlew.bat :modules:skill-val-forward-chaining-rule-lite:jar
.\gradlew.bat :modules:skill-val-specification-pattern-dsl:jar
.\gradlew.bat :modules:skill-val-fluent-object-validator:jar
.\gradlew.bat :modules:skill-val-cross-field-invariant-guard:jar
.\gradlew.bat :modules:skill-val-kr-postal-address-validator:jar
.\gradlew.bat :modules:skill-val-kr-vehicle-plate-validator:jar
.\gradlew.bat :modules:skill-val-kr-passport-driver-license:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.

---

## Batch 4 Expansion (20 Modules Total)

| # | Module | Key Class | Capability |
|---|---|---|---|
| 16 | `skill-val-vin-chassis-iso3779-check` | `VinIso3779Validator` | ISO 3779 17-char VIN check-digit validator & WMI/VDS/VIS parser |
| 17 | `skill-val-imei-luhn-device-validator` | `ImeiDeviceValidator` | 15-digit IMEI (Luhn) & 16-digit IMEISV mobile device validator |
| 18 | `skill-val-isin-cusip-sedol-validator` | `SecurityIdValidator` | Financial security identifier validator (ISIN, CUSIP, SEDOL) |
| 19 | `skill-val-ean-upc-gtin-barcode-check` | `GtinBarcodeValidator` | GS1 GTIN-8, UPC-A, EAN-13, GTIN-14 check-digit validator |
| 20 | `skill-val-doi-orcid-issn-validator` | `ScholarlyIdValidator` | Academic identifier validator for ORCID, ISSN, and DOI |


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-val-iso3166-country-code-map` | `Iso3166CountryRegistry` | ISO 3166-1 Alpha-2/Alpha-3 국가 코드 변환·검증기 |
| 22 | `skill-val-iso639-language-bcp47` | `Bcp47LanguageValidator` | ISO 639 언어 및 BCP 47 로케일 태그 파서·정규화기 |
| 23 | `skill-val-e164-international-phone` | `E164PhoneNormalizer` | ITU-T E.164 국제 전화번호 정규화·국가코드 추출기 |
| 24 | `skill-val-license-spdx-expression` | `SpdxExpressionEvaluator` | SPDX 오픈소스 라이선스 표현식 파서·정책 평가기 |
| 25 | `skill-val-xss-html-whitelist-sanitizer` | `HtmlWhitelistSanitizer` | 화이트리스트 태그/속성 기반 XSS 안전 HTML 정제기 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-val-css-url-protocol-guard`: CSS `url()`/`@import`/`expression()` XSS 프로토콜 가드 (`ValidationPolicyKit.inspectCss()`)
- `skill-val-file-magic-mime-verifier`: 바이너리 매직 바이트 시그니처 탐지·MIME 스푸핑 검증기 (`ValidationPolicyKit.matchesFileMagicMime()`)
- `skill-val-image-dimension-bomb-guard`: 무디코딩 PNG/GIF/BMP 헤더 해상도·픽셀 폭탄 방어기 (`ValidationPolicyKit.checkImageBomb()`)
- `skill-val-k-anonymity-generalizer`: 준식별자 일반화·k-익명성 동치 클래스 검증/억제기 (`ValidationPolicyKit.satisfiesKAnonymity()`)
- `skill-val-differential-privacy-laplace`: 입실론 프라이버시 예산 회계 지원 차분 프라이버시 라플라스 메커니즘 (`ValidationPolicyKit.newDifferentialPrivacy()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-val-consent-gdpr-audit-ledger`: `ValidationPolicyKit.newGdprConsentLedger()` — GDPR/개인정보보호법 동의 버전·철회 이력 검증기
- `skill-val-data-quality-completeness`: `ValidationPolicyKit.checkDataQuality(rows, rules)` — 테이블/배치 데이터 결측률·유일성·범위 DQ 규칙 검사기
- `skill-val-schema-drift-field-detector`: `ValidationPolicyKit.detectSchemaDrift(schema, payload)` — 입력 페이로드 스키마 타입·필드 변화 자동 탐지기
- `skill-val-enum-alias-lenient-parser`: `ValidationPolicyKit.newEnumAliasParser(enumType)` — 대소문자·별칭·코드 매핑 지원 관대한 Enum 파서
- `skill-val-cron-policy-safety-guard`: `ValidationPolicyKit.evaluateCronSafety(...)` — 초당 실행·과도한 빈도 위험 크론 표현식 차단 정책 가드


## Batch 8 Expansion (Modules #36–#40)
- `skill-val-quota-plan-entitlement`: `ValidationPolicyKit.newQuotaEntitlementEngine()` — 구독 플랜별 기능(Entitlement)·사용량 한도 검증 엔진
- `skill-val-age-gate-jurisdiction`: `ValidationPolicyKit.evaluateAgeGate(...)` — 국가별(COPPA/GDPR/한국) 미성년자/성인 연령 제한 판별기
- `skill-val-profanity-homoglyph-shield`: `ValidationPolicyKit.newProfanityShield(...)` — 특수기호·유사문자 치환 비속어·스팸 차단기
- `skill-val-disposable-email-domain`: `ValidationPolicyKit.isDisposableEmail(...)` — 일회용/임시 이메일 도메인 매칭 차단기
- `skill-val-password-hibp-pattern-guard`: `ValidationPolicyKit.checkKeyboardPasswordPattern(...)` — 키보드 연속패턴(`qwerty`/`1234`)·반복문자 취약 비밀번호 차단기

## Batch 9 Expansion (Modules #41–#45)
- `skill-val-json-payload-contract-check`: `ValidationPolicyKit.validateJsonPayloadContract(...)` — API 페이로드 필수 필드·타입·정규식 경량 계약 검사기
- `skill-val-rate-abuse-bot-heuristics`: `ValidationPolicyKit.assessBotRisk(...)` — User-Agent·헤더 누락·초고속 요청 간격 봇 휴리스틱 점수기
- `skill-val-duplicate-submission-guard`: `ValidationPolicyKit.newDuplicateSubmissionGuard(...)` — 페이로드 해시 기반 단시간 중복 폼/결제 제출 차단기
- `skill-val-unicode-bidi-trojan-guard`: `ValidationPolicyKit.scanUnicodeBidiTrojan(text)` — Trojan Source 유니코드 BiDi 제어문자 탐지·제거기
- `skill-val-ldap-filter-dn-escaper`: `ValidationPolicyKit.escapeLdapFilterValue(...)` / `escapeLdapDnValue(...)` — RFC 4514/4515 LDAP 인젝션 이스케이퍼

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-val-ip-geofence-country-policy`: `ValidationPolicyKit.allowCountriesOnly(...)` — 국가코드 기반 허용/차단 지오펜싱 정책 엔진
- `skill-val-xpath-injection-sanitizer`: `ValidationPolicyKit.quoteXPathLiteral(input)` — XPath 1.0 리터럴 안전 인용·인젝션 탐지기
- `skill-val-csv-formula-injection-guard`: `ValidationPolicyKit.neutralizeCsvFormula(cell)` — OWASP CWE-1236 CSV/Excel 수식 인젝션 방어기
- `skill-val-open-redirect-target-guard`: `ValidationPolicyKit.isSafeRedirectTarget(target, hosts)` — Open Redirect 방어 검증기
- `skill-val-policy-as-code-opa-lite`: `ValidationPolicyKit.newPolicyAsCodeEvaluator()` — Explicit Deny 우선 OPA-Lite Policy-as-Code 평가기
