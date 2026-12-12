package com.msp.cloud.configschema;

import java.net.URI;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fail-fast startup configuration schema validator.
 *
 * <p>Validates required keys, types ({@code STRING}, {@code INT}, {@code LONG}, {@code BOOLEAN},
 * {@code URL}, {@code DURATION}), numeric min/max bounds, and allowed enum values, collecting
 * <b>all</b> violations in a single {@link ValidationReport}.
 */
public final class ConfigSchemaValidator {

    private static final Pattern SHORTHAND_DURATION = Pattern.compile("^(\\d+)(ms|s|m|h|d)$");

    private final Map<String, ConfigKeyRule> rules;
    private final boolean failOnUnknownKeys;

    private ConfigSchemaValidator(Map<String, ConfigKeyRule> rules, boolean failOnUnknownKeys) {
        this.rules = Collections.unmodifiableMap(new LinkedHashMap<>(rules));
        this.failOnUnknownKeys = failOnUnknownKeys;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Map<String, ConfigKeyRule> rules() {
        return rules;
    }

    /**
     * Validates {@code config} against all registered rules and collects every violation.
     */
    public ValidationReport validate(Map<String, String> config) {
        Objects.requireNonNull(config, "config must not be null");
        List<ValidationViolation> violations = new ArrayList<>();

        for (ConfigKeyRule rule : rules.values()) {
            String raw = config.get(rule.key());
            if (raw == null || raw.isBlank()) {
                if (rule.required()) {
                    violations.add(new ValidationViolation(
                            rule.key(),
                            ValidationViolation.CODE_MISSING_REQUIRED,
                            "Required configuration key is missing or blank",
                            raw));
                }
                continue;
            }

            String trimmed = raw.trim();
            boolean typeOk = validateTypeAndBounds(rule, trimmed, violations);

            if (typeOk && !rule.allowedValues().isEmpty() && !rule.allowedValues().contains(trimmed)) {
                violations.add(new ValidationViolation(
                        rule.key(),
                        ValidationViolation.CODE_INVALID_ENUM_VALUE,
                        "Value '" + trimmed + "' is not in allowed set " + rule.allowedValues(),
                        trimmed));
            }
        }

        if (failOnUnknownKeys) {
            for (String key : config.keySet()) {
                if (key != null && !rules.containsKey(key)) {
                    violations.add(new ValidationViolation(
                            key,
                            ValidationViolation.CODE_UNKNOWN_KEY,
                            "Unexpected configuration key not declared in schema",
                            config.get(key)));
                }
            }
        }

        return new ValidationReport(violations);
    }

    /**
     * Validates {@code config} and immediately throws {@link ConfigSchemaValidationException}
     * if any violation is found.
     */
    public void validateOrThrow(Map<String, String> config) {
        validate(config).throwIfInvalid();
    }

    private boolean validateTypeAndBounds(
            ConfigKeyRule rule, String value, List<ValidationViolation> violations) {
        return switch (rule.type()) {
            case STRING -> true;
            case INT -> {
                try {
                    int parsed = Integer.parseInt(value);
                    checkBounds(rule, parsed, value, violations);
                    yield true;
                } catch (NumberFormatException e) {
                    violations.add(new ValidationViolation(
                            rule.key(),
                            ValidationViolation.CODE_INVALID_TYPE,
                            "Expected INT, got '" + value + "'",
                            value));
                    yield false;
                }
            }
            case LONG -> {
                try {
                    long parsed = Long.parseLong(value);
                    checkBounds(rule, parsed, value, violations);
                    yield true;
                } catch (NumberFormatException e) {
                    violations.add(new ValidationViolation(
                            rule.key(),
                            ValidationViolation.CODE_INVALID_TYPE,
                            "Expected LONG, got '" + value + "'",
                            value));
                    yield false;
                }
            }
            case BOOLEAN -> {
                if ("true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value)) {
                    yield true;
                }
                violations.add(new ValidationViolation(
                        rule.key(),
                        ValidationViolation.CODE_INVALID_TYPE,
                        "Expected BOOLEAN ('true' or 'false'), got '" + value + "'",
                        value));
                yield false;
            }
            case URL -> {
                if (isValidUrl(value)) {
                    yield true;
                }
                violations.add(new ValidationViolation(
                        rule.key(),
                        ValidationViolation.CODE_INVALID_TYPE,
                        "Expected valid URL with scheme and host, got '" + value + "'",
                        value));
                yield false;
            }
            case DURATION -> {
                if (isValidDuration(value)) {
                    yield true;
                }
                violations.add(new ValidationViolation(
                        rule.key(),
                        ValidationViolation.CODE_INVALID_TYPE,
                        "Expected DURATION (ISO-8601 like PT30S or shorthand like 500ms, 10s, 5m), got '" + value + "'",
                        value));
                yield false;
            }
        };
    }

    private static void checkBounds(
            ConfigKeyRule rule, long parsed, String raw, List<ValidationViolation> violations) {
        if (rule.min() != null && parsed < rule.min()) {
            violations.add(new ValidationViolation(
                    rule.key(),
                    ValidationViolation.CODE_OUT_OF_RANGE,
                    "Value " + parsed + " is less than minimum " + rule.min(),
                    raw));
        }
        if (rule.max() != null && parsed > rule.max()) {
            violations.add(new ValidationViolation(
                    rule.key(),
                    ValidationViolation.CODE_OUT_OF_RANGE,
                    "Value " + parsed + " exceeds maximum " + rule.max(),
                    raw));
        }
    }

    private static boolean isValidUrl(String value) {
        try {
            URI uri = URI.create(value);
            if (uri.getScheme() == null || uri.getScheme().isBlank()) {
                return false;
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                return false;
            }
            uri.toURL();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isValidDuration(String value) {
        Matcher matcher = SHORTHAND_DURATION.matcher(value);
        if (matcher.matches()) {
            try {
                Long.parseLong(matcher.group(1));
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        try {
            Duration.parse(value);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    public static final class Builder {
        private final Map<String, ConfigKeyRule> rules = new LinkedHashMap<>();
        private boolean failOnUnknownKeys = false;

        public Builder rule(ConfigKeyRule rule) {
            Objects.requireNonNull(rule, "rule must not be null");
            rules.put(rule.key(), rule);
            return this;
        }

        public Builder requireString(String key) {
            return rule(ConfigKeyRule.builder(key, ConfigValueType.STRING).required().build());
        }

        public Builder requireInt(String key, long min, long max) {
            return rule(ConfigKeyRule.builder(key, ConfigValueType.INT).required().range(min, max).build());
        }

        public Builder requireLong(String key, long min, long max) {
            return rule(ConfigKeyRule.builder(key, ConfigValueType.LONG).required().range(min, max).build());
        }

        public Builder requireBoolean(String key) {
            return rule(ConfigKeyRule.builder(key, ConfigValueType.BOOLEAN).required().build());
        }

        public Builder requireUrl(String key) {
            return rule(ConfigKeyRule.builder(key, ConfigValueType.URL).required().build());
        }

        public Builder requireDuration(String key) {
            return rule(ConfigKeyRule.builder(key, ConfigValueType.DURATION).required().build());
        }

        public Builder requireEnum(String key, String... allowedValues) {
            return rule(ConfigKeyRule.builder(key, ConfigValueType.STRING)
                    .required()
                    .allowedValues(allowedValues)
                    .build());
        }

        public Builder failOnUnknownKeys(boolean failOnUnknownKeys) {
            this.failOnUnknownKeys = failOnUnknownKeys;
            return this;
        }

        public ConfigSchemaValidator build() {
            return new ConfigSchemaValidator(rules, failOnUnknownKeys);
        }
    }
}
