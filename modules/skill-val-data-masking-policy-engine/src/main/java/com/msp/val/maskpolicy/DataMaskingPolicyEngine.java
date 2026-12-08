package com.msp.val.maskpolicy;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pure Java 21 declarative field-level data masking policy engine operating over arbitrarily nested Maps and Lists.
 * Input structures are never mutated; a deep-copied masked structure is returned.
 */
public final class DataMaskingPolicyEngine {

    private static final HexFormat HEX = HexFormat.of();

    private final List<MaskingRule> rules;

    public DataMaskingPolicyEngine(List<MaskingRule> rules) {
        if (rules == null) {
            throw new IllegalArgumentException("Rules list must not be null");
        }
        for (MaskingRule rule : rules) {
            if (rule == null) {
                throw new IllegalArgumentException("Masking rule must not be null");
            }
        }
        this.rules = List.copyOf(rules);
    }

    public static Builder builder() {
        return new Builder();
    }

    public List<MaskingRule> rules() {
        return rules;
    }

    /**
     * Deep-copies {@code data} and applies all matching masking rules without mutating the original map.
     */
    public Map<String, Object> mask(Map<String, Object> data) {
        if (data == null) {
            throw new IllegalArgumentException("Input data map must not be null");
        }
        return maskMap(data, List.of());
    }

    /**
     * Applies a single {@link MaskingRule} directly to a scalar value.
     */
    public static Object applyStrategy(Object value, MaskingRule rule) {
        if (rule == null) {
            throw new IllegalArgumentException("Masking rule must not be null");
        }
        if (rule.strategy() == MaskingStrategy.NULLIFY) {
            return null;
        }
        if (rule.strategy() == MaskingStrategy.REDACT) {
            return rule.redactText();
        }
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        return switch (rule.strategy()) {
            case PARTIAL_KEEP_ENDS -> maskPartialKeepEnds(text, rule.keepPrefix(), rule.keepSuffix());
            case EMAIL_MASK -> maskEmail(text);
            case PHONE_MASK -> maskPhone(text);
            case SHA256_HASH -> sha256Hex(rule.hashSalt() + text);
            case REDACT -> rule.redactText();
            case NULLIFY -> null;
        };
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> maskMap(Map<?, ?> source, List<String> currentPath) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            String key = String.valueOf(entry.getKey());
            Object value = entry.getValue();

            List<String> nextPath = new ArrayList<>(currentPath.size() + 1);
            nextPath.addAll(currentPath);
            nextPath.add(key);

            Optional<MaskingRule> matchedRule = findFirstMatchingRule(nextPath);
            if (matchedRule.isPresent()) {
                MaskingRule rule = matchedRule.get();
                if (value instanceof Map<?, ?> && rule.strategy() != MaskingStrategy.REDACT && rule.strategy() != MaskingStrategy.NULLIFY) {
                    result.put(key, maskMap((Map<?, ?>) value, nextPath));
                } else if (value instanceof List<?> && rule.strategy() != MaskingStrategy.REDACT && rule.strategy() != MaskingStrategy.NULLIFY) {
                    result.put(key, maskList((List<?>) value, nextPath, rule));
                } else {
                    result.put(key, applyStrategy(value, rule));
                }
            } else if (value instanceof Map<?, ?> nestedMap) {
                result.put(key, maskMap(nestedMap, nextPath));
            } else if (value instanceof List<?> nestedList) {
                result.put(key, maskList(nestedList, nextPath, null));
            } else {
                result.put(key, value);
            }
        }
        return result;
    }

    private List<Object> maskList(List<?> source, List<String> currentPath, MaskingRule elementRule) {
        List<Object> result = new ArrayList<>(source.size());
        for (int i = 0; i < source.size(); i++) {
            Object item = source.get(i);
            List<String> elemPath = new ArrayList<>(currentPath.size() + 1);
            elemPath.addAll(currentPath);
            elemPath.add(String.valueOf(i));

            if (item instanceof Map<?, ?> nestedMap) {
                result.add(maskMap(nestedMap, elemPath));
            } else if (item instanceof List<?> nestedList) {
                result.add(maskList(nestedList, elemPath, elementRule));
            } else if (elementRule != null) {
                result.add(applyStrategy(item, elementRule));
            } else {
                Optional<MaskingRule> rule = findFirstMatchingRule(elemPath);
                result.add(rule.map(r -> applyStrategy(item, r)).orElse(item));
            }
        }
        return result;
    }

    private Optional<MaskingRule> findFirstMatchingRule(List<String> path) {
        for (MaskingRule rule : rules) {
            if (matchesPath(rule.fieldPattern(), path)) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }

    static boolean matchesPath(String pattern, List<String> path) {
        if (path.isEmpty()) {
            return false;
        }
        // Unqualified field name matches the leaf key at any depth
        if (!pattern.contains(".")) {
            return "*".equals(pattern) || pattern.equals(path.get(path.size() - 1));
        }
        String[] patSegs = pattern.split("\\.");
        return matchSegments(patSegs, 0, path, 0);
    }

    private static boolean matchSegments(String[] pat, int pi, List<String> path, int xi) {
        while (pi < pat.length && xi < path.size()) {
            if ("**".equals(pat[pi])) {
                if (pi == pat.length - 1) {
                    return true;
                }
                for (int skip = xi; skip <= path.size(); skip++) {
                    if (matchSegments(pat, pi + 1, path, skip)) {
                        return true;
                    }
                }
                return false;
            }
            if (!"*".equals(pat[pi]) && !pat[pi].equals(path.get(xi))) {
                return false;
            }
            pi++;
            xi++;
        }
        while (pi < pat.length && "**".equals(pat[pi])) {
            pi++;
        }
        return pi == pat.length && xi == path.size();
    }

    private static String maskPartialKeepEnds(String value, int keepPrefix, int keepSuffix) {
        int len = value.length();
        if (len == 0) {
            return "";
        }
        if (len <= keepPrefix + keepSuffix) {
            return "*".repeat(len);
        }
        String prefix = value.substring(0, keepPrefix);
        String suffix = value.substring(len - keepSuffix);
        int maskedLen = len - keepPrefix - keepSuffix;
        return prefix + "*".repeat(maskedLen) + suffix;
    }

    private static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0 || at == email.length() - 1) {
            return maskPartialKeepEnds(email, 1, 1);
        }
        String local = email.substring(0, at);
        String domain = email.substring(at);
        if (local.length() == 1) {
            return "*" + domain;
        }
        return local.charAt(0) + "***" + domain;
    }

    private static String maskPhone(String phone) {
        int totalDigits = 0;
        for (int i = 0; i < phone.length(); i++) {
            if (Character.isDigit(phone.charAt(i))) {
                totalDigits++;
            }
        }
        if (totalDigits <= 4) {
            return "*".repeat(phone.length());
        }
        int keepLeading = totalDigits >= 10 ? 3 : 2;
        int keepTrailing = 4;
        if (keepLeading + keepTrailing >= totalDigits) {
            keepLeading = Math.max(0, totalDigits - keepTrailing - 1);
        }

        StringBuilder sb = new StringBuilder(phone.length());
        int digitIndex = 0;
        for (int i = 0; i < phone.length(); i++) {
            char c = phone.charAt(i);
            if (Character.isDigit(c)) {
                if (digitIndex < keepLeading || digitIndex >= totalDigits - keepTrailing) {
                    sb.append(c);
                } else {
                    sb.append('*');
                }
                digitIndex++;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HEX.formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    public static final class Builder {
        private final List<MaskingRule> rules = new ArrayList<>();

        public Builder rule(MaskingRule rule) {
            rules.add(rule);
            return this;
        }

        public Builder rule(String fieldPattern, MaskingStrategy strategy) {
            rules.add(MaskingRule.of(fieldPattern, strategy));
            return this;
        }

        public DataMaskingPolicyEngine build() {
            return new DataMaskingPolicyEngine(rules);
        }
    }
}
