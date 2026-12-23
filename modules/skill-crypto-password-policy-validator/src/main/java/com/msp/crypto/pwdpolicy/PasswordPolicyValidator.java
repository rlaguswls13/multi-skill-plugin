package com.msp.crypto.pwdpolicy;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * NIST SP 800-63B inspired password policy, dictionary, context-word, and repetition validator.
 */
public final class PasswordPolicyValidator {

    public record Policy(
            int minLength,
            int maxLength,
            int maxConsecutiveRepeatedChars,
            boolean disallowContextWords,
            Set<String> bannedWords
    ) {
        public Policy {
            if (minLength < 1 || maxLength < minLength) {
                throw new IllegalArgumentException("Invalid length bounds");
            }
            if (maxConsecutiveRepeatedChars < 1) {
                throw new IllegalArgumentException("maxConsecutiveRepeatedChars must be >= 1");
            }
            Set<String> normalized = new HashSet<>();
            if (bannedWords != null) {
                for (String w : bannedWords) {
                    if (w != null && !w.isBlank()) {
                        normalized.add(w.toLowerCase(Locale.ROOT));
                    }
                }
            }
            bannedWords = Set.copyOf(normalized);
        }

        public static Policy nistRecommended() {
            return new Policy(8, 128, 3, true, Set.of(
                    "password", "12345678", "qwerty123", "letmein", "admin123", "welcome1"
            ));
        }
    }

    public record ValidationResult(boolean valid, List<String> violations) {
    }

    private final Policy policy;

    public PasswordPolicyValidator(Policy policy) {
        this.policy = Objects.requireNonNull(policy, "policy must not be null");
    }

    public ValidationResult validate(String password, List<String> contextTokens) {
        List<String> violations = new ArrayList<>();
        if (password == null || password.isEmpty()) {
            violations.add("PASSWORD_EMPTY");
            return new ValidationResult(false, List.copyOf(violations));
        }
        int cpLen = password.codePointCount(0, password.length());
        if (cpLen < policy.minLength()) {
            violations.add("TOO_SHORT:min=" + policy.minLength());
        }
        if (cpLen > policy.maxLength()) {
            violations.add("TOO_LONG:max=" + policy.maxLength());
        }
        if (hasExcessiveRepetition(password, policy.maxConsecutiveRepeatedChars())) {
            violations.add("EXCESSIVE_REPETITION");
        }
        String lower = password.toLowerCase(Locale.ROOT);
        for (String banned : policy.bannedWords()) {
            if (lower.equals(banned) || (banned.length() >= 6 && lower.contains(banned))) {
                violations.add("BANNED_DICTIONARY_WORD:" + banned);
                break;
            }
        }
        if (policy.disallowContextWords() && contextTokens != null) {
            for (String token : contextTokens) {
                if (token != null && token.length() >= 4 && lower.contains(token.toLowerCase(Locale.ROOT))) {
                    violations.add("CONTAINS_CONTEXT_TOKEN");
                    break;
                }
            }
        }
        return new ValidationResult(violations.isEmpty(), List.copyOf(violations));
    }

    public ValidationResult validate(String password) {
        return validate(password, List.of());
    }

    private static boolean hasExcessiveRepetition(String s, int maxRun) {
        int run = 1;
        for (int i = 1; i < s.length(); i++) {
            if (s.charAt(i) == s.charAt(i - 1)) {
                run++;
                if (run > maxRun) {
                    return true;
                }
            } else {
                run = 1;
            }
        }
        return false;
    }
}
