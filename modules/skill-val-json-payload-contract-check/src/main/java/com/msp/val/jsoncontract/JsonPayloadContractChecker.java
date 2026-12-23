package com.msp.val.jsoncontract;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Pure Java 21 lightweight API JSON-Map payload required-field, type, and regex contract checker.
 */
public final class JsonPayloadContractChecker {

    public enum ExpectedType { STRING, NUMBER, BOOLEAN, LIST, OBJECT }

    public record FieldRule(String fieldName, boolean required, ExpectedType type, String regex) {
        public static FieldRule requiredString(String field, String regex) {
            return new FieldRule(field, true, ExpectedType.STRING, regex);
        }

        public static FieldRule requiredType(String field, ExpectedType type) {
            return new FieldRule(field, true, type, null);
        }
    }

    public record ContractReport(boolean valid, List<String> violations) {
    }

    private JsonPayloadContractChecker() {
    }

    public static ContractReport validate(Map<String, Object> payload, List<FieldRule> rules) {
        Objects.requireNonNull(payload, "payload must not be null");
        Objects.requireNonNull(rules, "rules must not be null");
        List<String> violations = new ArrayList<>();
        for (FieldRule rule : rules) {
            Object val = payload.get(rule.fieldName());
            if (val == null) {
                if (rule.required()) {
                    violations.add("Missing required field: " + rule.fieldName());
                }
                continue;
            }
            if (!matchesType(val, rule.type())) {
                violations.add("Field '" + rule.fieldName() + "' expected " + rule.type()
                        + " but got " + val.getClass().getSimpleName());
                continue;
            }
            if (rule.regex() != null && val instanceof String s && !Pattern.matches(rule.regex(), s)) {
                violations.add("Field '" + rule.fieldName() + "' failed pattern: " + rule.regex());
            }
        }
        return new ContractReport(violations.isEmpty(), List.copyOf(violations));
    }

    private static boolean matchesType(Object val, ExpectedType type) {
        return switch (type) {
            case STRING -> val instanceof String;
            case NUMBER -> val instanceof Number;
            case BOOLEAN -> val instanceof Boolean;
            case LIST -> val instanceof List<?>;
            case OBJECT -> val instanceof Map<?, ?>;
        };
    }
}
