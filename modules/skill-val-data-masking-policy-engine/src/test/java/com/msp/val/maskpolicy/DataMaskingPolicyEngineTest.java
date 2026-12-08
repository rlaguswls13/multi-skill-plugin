package com.msp.val.maskpolicy;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DataMaskingPolicyEngineTest {

    @Test
    void appliesAllSixMaskingStrategiesCorrectly() {
        DataMaskingPolicyEngine engine = DataMaskingPolicyEngine.builder()
                .rule(MaskingRule.partialKeepEnds("cardNumber", 4, 4))
                .rule("email", MaskingStrategy.EMAIL_MASK)
                .rule("phone", MaskingStrategy.PHONE_MASK)
                .rule("nationalId", MaskingStrategy.SHA256_HASH)
                .rule("password", MaskingStrategy.REDACT)
                .rule("internalNote", MaskingStrategy.NULLIFY)
                .build();

        Map<String, Object> input = new LinkedHashMap<>();
        input.put("cardNumber", "4111-2222-3333-4444");
        input.put("email", "alice@example.com");
        input.put("phone", "010-1234-5678");
        input.put("nationalId", "900101-1234567");
        input.put("password", "s3cr3t!");
        input.put("internalNote", "VIP customer");
        input.put("publicName", "Alice");

        Map<String, Object> masked = engine.mask(input);

        assertEquals("4111***********4444", masked.get("cardNumber"));
        assertEquals("a***@example.com", masked.get("email"));
        assertEquals("010-****-5678", masked.get("phone"));
        assertEquals(64, ((String) masked.get("nationalId")).length());
        assertEquals("[REDACTED]", masked.get("password"));
        assertTrue(masked.containsKey("internalNote"));
        assertNull(masked.get("internalNote"));
        assertEquals("Alice", masked.get("publicName"));
    }

    @Test
    void masksNestedMapsAndListsUsingDotAndWildcardPaths() {
        DataMaskingPolicyEngine engine = DataMaskingPolicyEngine.builder()
                .rule("customer.contact.email", MaskingStrategy.EMAIL_MASK)
                .rule("users.*.phone", MaskingStrategy.PHONE_MASK)
                .rule("**.secretToken", MaskingStrategy.REDACT)
                .build();

        Map<String, Object> payload = Map.of(
                "customer", Map.of(
                        "contact", Map.of("email", "bob@corp.io", "secretToken", "tok_123")
                ),
                "users", List.of(
                        Map.of("name", "u1", "phone", "010-9876-5432"),
                        Map.of("name", "u2", "phone", "010-1111-2222")
                )
        );

        Map<String, Object> masked = engine.mask(payload);
        @SuppressWarnings("unchecked")
        Map<String, Object> contact = (Map<String, Object>) ((Map<String, Object>) masked.get("customer")).get("contact");
        assertEquals("b***@corp.io", contact.get("email"));
        assertEquals("[REDACTED]", contact.get("secretToken"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> users = (List<Map<String, Object>>) masked.get("users");
        assertEquals("010-****-5432", users.get(0).get("phone"));
        assertEquals("010-****-2222", users.get(1).get("phone"));
    }

    @Test
    void doesNotMutateOriginalInputMap() {
        DataMaskingPolicyEngine engine = DataMaskingPolicyEngine.builder()
                .rule("email", MaskingStrategy.EMAIL_MASK)
                .build();

        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("email", "charlie@example.com");
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("profile", nested);

        Map<String, Object> masked = engine.mask(original);
        assertEquals("charlie@example.com", nested.get("email"));
        @SuppressWarnings("unchecked")
        Map<String, Object> maskedProfile = (Map<String, Object>) masked.get("profile");
        assertEquals("c***@example.com", maskedProfile.get("email"));
    }

    @Test
    void partialKeepEndsNeverLeaksShortStrings() {
        MaskingRule rule = MaskingRule.partialKeepEnds("pin", 2, 2);
        assertEquals("****", DataMaskingPolicyEngine.applyStrategy("1234", rule));
        assertEquals("***", DataMaskingPolicyEngine.applyStrategy("123", rule));
        assertEquals("12*45", DataMaskingPolicyEngine.applyStrategy("12345", rule));
    }

    @Test
    void sha256HashIsDeterministicAndSupportsSalt() {
        MaskingRule unsalted = MaskingRule.of("ssn", MaskingStrategy.SHA256_HASH);
        MaskingRule salted = MaskingRule.sha256("ssn", "tenant-salt-1:");

        String h1 = (String) DataMaskingPolicyEngine.applyStrategy("123-45-6789", unsalted);
        String h2 = (String) DataMaskingPolicyEngine.applyStrategy("123-45-6789", unsalted);
        String h3 = (String) DataMaskingPolicyEngine.applyStrategy("123-45-6789", salted);

        assertEquals(h1, h2);
        assertNotEquals(h1, h3);
        assertEquals(64, h3.length());
    }

    @Test
    void validatesInvalidRulesAndInputs() {
        assertThrows(IllegalArgumentException.class, () -> MaskingRule.of(" ", MaskingStrategy.REDACT));
        assertThrows(IllegalArgumentException.class, () -> MaskingRule.of("email", null));
        assertThrows(IllegalArgumentException.class, () -> MaskingRule.partialKeepEnds("card", -1, 2));
        assertThrows(IllegalArgumentException.class, () -> new DataMaskingPolicyEngine(null));

        DataMaskingPolicyEngine engine = DataMaskingPolicyEngine.builder().build();
        assertThrows(IllegalArgumentException.class, () -> engine.mask(null));
    }
}
