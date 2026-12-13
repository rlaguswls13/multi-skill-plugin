package com.msp.obs.piimasker;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Real-time sensitive PII auto-masker for log messages and MDC maps.
 * Supports Luhn-verified credit cards, Korean RRNs, JWTs, Bearer tokens, API keys, emails,
 * Korean mobile numbers, and user-defined custom regex rules.
 */
public final class LogPiiAutoMasker {

    private static final Pattern JWT_PATTERN =
            Pattern.compile("\\beyJ[A-Za-z0-9_-]{5,}\\.eyJ[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]{5,}\\b");

    private static final Pattern BEARER_PATTERN =
            Pattern.compile("(?i)(Bearer\\s+)([A-Za-z0-9._~+/=-]{8,})");

    private static final Pattern API_KEY_KV_PATTERN =
            Pattern.compile("(?i)((?:api[_-]?key|x-api-key|secret[_-]?key|access[_-]?token)\\s*[:=]\\s*[\"']?)([A-Za-z0-9._-]{8,})([\"']?)");

    private static final Pattern API_KEY_PREFIX_PATTERN =
            Pattern.compile("\\b(?:sk_live_|sk_test_|pk_live_|pk_test_|ghp_|AKIA)[A-Za-z0-9_-]{12,}\\b");

    private static final Pattern CREDIT_CARD_CANDIDATE_PATTERN =
            Pattern.compile("(?<!\\d)(?:\\d[ -]?){13,18}\\d(?!\\d)");

    private static final Pattern KOREAN_RRN_PATTERN =
            Pattern.compile("(?<!\\d)(\\d{2}(?:0[1-9]|1[0-2])(?:0[1-9]|[12]\\d|3[01]))-([1-8]\\d{6})(?!\\d)");

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("([A-Za-z0-9._%+-]{1,64})@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})");

    private static final Pattern KOREAN_PHONE_PATTERN =
            Pattern.compile("(?<!\\d)(01[016789])[-.\\s]?(\\d{3,4})[-.\\s]?(\\d{4})(?!\\d)");

    private final PiiMaskerConfig config;

    public LogPiiAutoMasker() {
        this(PiiMaskerConfig.defaults());
    }

    public LogPiiAutoMasker(PiiMaskerConfig config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    public PiiMaskerConfig config() {
        return config;
    }

    public String mask(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        String result = input;

        if (config.isEnabled(PiiType.JWT)) {
            result = JWT_PATTERN.matcher(result).replaceAll("eyJ***[JWT_MASKED]");
        }
        if (config.isEnabled(PiiType.BEARER_TOKEN)) {
            result = maskBearer(result);
        }
        if (config.isEnabled(PiiType.API_KEY)) {
            result = maskApiKeyKv(result);
            result = API_KEY_PREFIX_PATTERN.matcher(result).replaceAll("***[API_KEY_MASKED]");
        }
        if (config.isEnabled(PiiType.CREDIT_CARD)) {
            result = maskCreditCards(result);
        }
        if (config.isEnabled(PiiType.KOREAN_RRN)) {
            result = KOREAN_RRN_PATTERN.matcher(result).replaceAll("$1-*******");
        }
        if (config.isEnabled(PiiType.EMAIL)) {
            result = maskEmails(result);
        }
        if (config.isEnabled(PiiType.KOREAN_PHONE)) {
            result = KOREAN_PHONE_PATTERN.matcher(result).replaceAll("$1-****-$3");
        }
        for (CustomMaskRule rule : config.customRules()) {
            result = applyCustomRule(result, rule);
        }
        return result;
    }

    public Map<String, String> maskMap(Map<String, String> mdc) {
        if (mdc == null || mdc.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> masked = new LinkedHashMap<>(mdc.size());
        for (Map.Entry<String, String> entry : mdc.entrySet()) {
            masked.put(entry.getKey(), mask(entry.getValue()));
        }
        return Collections.unmodifiableMap(masked);
    }

    public static boolean isValidLuhn(String digits) {
        if (digits == null || digits.length() < 13 || digits.length() > 19) {
            return false;
        }
        int sum = 0;
        boolean doubleDigit = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            char ch = digits.charAt(i);
            if (ch < '0' || ch > '9') {
                return false;
            }
            int d = ch - '0';
            if (doubleDigit) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }

    private static String maskBearer(String text) {
        Matcher matcher = BEARER_PATTERN.matcher(text);
        if (!matcher.find()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length());
        do {
            String replacement = matcher.group(1) + "***[TOKEN_MASKED]";
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        } while (matcher.find());
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static String maskApiKeyKv(String text) {
        Matcher matcher = API_KEY_KV_PATTERN.matcher(text);
        if (!matcher.find()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length());
        do {
            String replacement = matcher.group(1) + "***[API_KEY_MASKED]" + matcher.group(3);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        } while (matcher.find());
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static String maskCreditCards(String text) {
        Matcher matcher = CREDIT_CARD_CANDIDATE_PATTERN.matcher(text);
        if (!matcher.find()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length());
        do {
            String raw = matcher.group();
            String digits = extractDigits(raw);
            if (isValidLuhn(digits)) {
                String masked = maskAllDigitsExceptLastFour(raw, digits.length());
                matcher.appendReplacement(sb, Matcher.quoteReplacement(masked));
            } else {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(raw));
            }
        } while (matcher.find());
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static String extractDigits(String raw) {
        StringBuilder digits = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            }
        }
        return digits.toString();
    }

    private static String maskAllDigitsExceptLastFour(String raw, int totalDigits) {
        int digitsToMask = totalDigits - 4;
        int seenDigits = 0;
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= '0' && c <= '9') {
                if (seenDigits < digitsToMask) {
                    out.append('*');
                } else {
                    out.append(c);
                }
                seenDigits++;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static String maskEmails(String text) {
        Matcher matcher = EMAIL_PATTERN.matcher(text);
        if (!matcher.find()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length());
        do {
            String local = matcher.group(1);
            String domain = matcher.group(2);
            int visible = local.length() >= 3 ? 2 : 1;
            String masked = local.substring(0, visible) + "***@" + domain;
            matcher.appendReplacement(sb, Matcher.quoteReplacement(masked));
        } while (matcher.find());
        matcher.appendTail(sb);
        return sb.toString();
    }

    private static String applyCustomRule(String text, CustomMaskRule rule) {
        Matcher matcher = rule.pattern().matcher(text);
        if (!matcher.find()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length());
        do {
            String replacement = rule.replacer().apply(matcher.group());
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement == null ? "" : replacement));
        } while (matcher.find());
        matcher.appendTail(sb);
        return sb.toString();
    }
}
