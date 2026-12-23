package com.msp.crypto.pwdpolicy;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PasswordPolicyValidatorTest {

    private final PasswordPolicyValidator validator =
            new PasswordPolicyValidator(PasswordPolicyValidator.Policy.nistRecommended());

    @Test
    void acceptsStrongPassphrase() {
        var res = validator.validate("correct-horse-battery-staple-2026", List.of("alice", "acme"));
        assertTrue(res.valid());
        assertTrue(res.violations().isEmpty());
    }

    @Test
    void rejectsTooShortAndBannedDictionary() {
        var shortRes = validator.validate("abc");
        assertFalse(shortRes.valid());
        assertTrue(shortRes.violations().stream().anyMatch(v -> v.startsWith("TOO_SHORT")));

        var dictRes = validator.validate("myPassword2026!");
        assertFalse(dictRes.valid());
        assertTrue(dictRes.violations().stream().anyMatch(v -> v.startsWith("BANNED_DICTIONARY_WORD")));
    }

    @Test
    void rejectsContextTokenAndExcessiveRepetition() {
        var ctxRes = validator.validate("hello-alice-99", List.of("alice@example.com", "alice"));
        assertFalse(ctxRes.valid());
        assertTrue(ctxRes.violations().contains("CONTAINS_CONTEXT_TOKEN"));

        var repRes = validator.validate("abccccde12");
        assertFalse(repRes.valid());
        assertTrue(repRes.violations().contains("EXCESSIVE_REPETITION"));
    }
}
