package com.msp.obs.piimasker;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LogPiiAutoMaskerTest {

    private final LogPiiAutoMasker masker = new LogPiiAutoMasker();

    @Test
    void shouldMaskLuhnValidCreditCardsAndIgnoreNonLuhnNumbers() {
        // 4111-1111-1111-1111 is Luhn-valid; 4111-1111-1111-1112 is NOT Luhn-valid
        assertTrue(LogPiiAutoMasker.isValidLuhn("4111111111111111"));
        assertFalse(LogPiiAutoMasker.isValidLuhn("4111111111111112"));

        String input = "card=4111-1111-1111-1111 orderRef=4111111111111112";
        String masked = masker.mask(input);
        assertEquals("card=****-****-****-1111 orderRef=4111111111111112", masked);
    }

    @Test
    void shouldMaskKoreanRrnAndPhoneNumbers() {
        String input = "customer rrn=900101-1234567 phone=010-9876-5432 alt=01012345678";
        String masked = masker.mask(input);
        assertEquals("customer rrn=900101-******* phone=010-****-5432 alt=010-****-5678", masked);
    }

    @Test
    void shouldMaskBearerJwtAndApiKeys() {
        String jwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ1c2VyMSJ9.signaturePart12345";
        String input = "Authorization: Bearer " + jwt + " x-api-key=mySecretKey998877 stripe=sk_live_abc1234567890XYZ";
        String masked = masker.mask(input);

        assertFalse(masked.contains("signaturePart12345"));
        assertFalse(masked.contains("mySecretKey998877"));
        assertFalse(masked.contains("sk_live_abc1234567890XYZ"));
        assertTrue(masked.contains("***[TOKEN_MASKED]") || masked.contains("eyJ***[JWT_MASKED]"));
        assertTrue(masked.contains("x-api-key=***[API_KEY_MASKED]"));
        assertTrue(masked.contains("stripe=***[API_KEY_MASKED]"));
    }

    @Test
    void shouldMaskEmailsPreservingDomain() {
        String input = "notify alice.kim@company.co.kr and a@b.io";
        String masked = masker.mask(input);
        assertEquals("notify al***@company.co.kr and a***@b.io", masked);
    }

    @Test
    void shouldSupportCustomRulesAndSelectiveRuleDisabling() {
        PiiMaskerConfig config = PiiMaskerConfig.builder()
                .disable(PiiType.EMAIL)
                .addCustomRule("acct", "ACCT-\\d{6}", "ACCT-******")
                .build();
        LogPiiAutoMasker custom = new LogPiiAutoMasker(config);

        String input = "user=alice@example.com account=ACCT-987654 phone=010-1111-2222";
        String masked = custom.mask(input);
        assertEquals("user=alice@example.com account=ACCT-****** phone=010-****-2222", masked);
    }

    @Test
    void shouldMaskMdcMapValuesAndHandleNullOrEmptyInputs() {
        assertNull(masker.mask(null));
        assertEquals("", masker.mask(""));
        assertTrue(masker.maskMap(null).isEmpty());

        Map<String, String> mdc = new LinkedHashMap<>();
        mdc.put("userEmail", "bob@example.org");
        mdc.put("auth", "Bearer superSecretToken12345");
        mdc.put("traceId", "trace-001");

        Map<String, String> masked = masker.maskMap(mdc);
        assertEquals("bo***@example.org", masked.get("userEmail"));
        assertEquals("Bearer ***[TOKEN_MASKED]", masked.get("auth"));
        assertEquals("trace-001", masked.get("traceId"));
    }
}
