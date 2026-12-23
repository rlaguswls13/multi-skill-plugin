package com.msp.val.jsoncontract;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonPayloadContractCheckerTest {

    @Test
    void passesValidPayloadAgainstRules() {
        var rules = List.of(
                JsonPayloadContractChecker.FieldRule.requiredString("email", "^[^@]+@[^@]+$"),
                JsonPayloadContractChecker.FieldRule.requiredType("amount", JsonPayloadContractChecker.ExpectedType.NUMBER)
        );
        var report = JsonPayloadContractChecker.validate(Map.of("email", "a@b.com", "amount", 500), rules);
        assertTrue(report.valid());
        assertTrue(report.violations().isEmpty());
    }

    @Test
    void reportsMissingTypeAndRegexViolations() {
        var rules = List.of(
                JsonPayloadContractChecker.FieldRule.requiredString("email", "^[^@]+@[^@]+$"),
                JsonPayloadContractChecker.FieldRule.requiredType("amount", JsonPayloadContractChecker.ExpectedType.NUMBER),
                JsonPayloadContractChecker.FieldRule.requiredType("id", JsonPayloadContractChecker.ExpectedType.STRING)
        );
        var report = JsonPayloadContractChecker.validate(Map.of("email", "bad", "amount", "not-num"), rules);
        assertFalse(report.valid());
        assertEquals(3, report.violations().size());
    }

    @Test
    void ignoresAbsentOptionalField() {
        var rules = List.of(new JsonPayloadContractChecker.FieldRule(
                "memo", false, JsonPayloadContractChecker.ExpectedType.STRING, null));
        assertTrue(JsonPayloadContractChecker.validate(Map.of(), rules).valid());
    }
}
