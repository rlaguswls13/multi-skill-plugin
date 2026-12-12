package com.msp.cloud.configschema;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class ConfigSchemaValidatorTest {

    @Test
    void validConfigCoveringAllSixTypesPasses() {
        ConfigSchemaValidator validator = ConfigSchemaValidator.builder()
                .requireString("service.name")
                .requireInt("server.port", 1024, 65535)
                .requireLong("cache.maxBytes", 1024L, 10_000_000_000L)
                .requireBoolean("feature.strictMode")
                .requireUrl("api.endpoint")
                .requireDuration("http.timeout")
                .requireDuration("retry.backoff")
                .requireEnum("app.env", "dev", "stage", "prod")
                .build();

        Map<String, String> config = Map.of(
                "service.name", "checkout-api",
                "server.port", "8080",
                "cache.maxBytes", "5368709120",
                "feature.strictMode", "true",
                "api.endpoint", "https://api.example.com/v1",
                "http.timeout", "30s",
                "retry.backoff", "PT2M",
                "app.env", "prod"
        );

        ValidationReport report = validator.validate(config);
        assertTrue(report.isValid(), report.formatReport());
        assertDoesNotThrow(() -> validator.validateOrThrow(config));
    }

    @Test
    void collectsAllViolationsInSingleReport() {
        ConfigSchemaValidator validator = ConfigSchemaValidator.builder()
                .requireString("service.name")
                .requireInt("server.port", 1024, 65535)
                .requireBoolean("feature.debug")
                .requireUrl("api.endpoint")
                .requireDuration("http.timeout")
                .requireEnum("app.env", "dev", "prod")
                .build();

        Map<String, String> badConfig = Map.of(
                "server.port", "80",
                "feature.debug", "yes",
                "api.endpoint", "not-a-url",
                "http.timeout", "forever",
                "app.env", "qa"
        );

        ValidationReport report = validator.validate(badConfig);
        assertFalse(report.isValid());
        assertEquals(6, report.violations().size());

        Set<String> codes = report.violations().stream()
                .map(ValidationViolation::code)
                .collect(Collectors.toSet());
        assertTrue(codes.contains(ValidationViolation.CODE_MISSING_REQUIRED));
        assertTrue(codes.contains(ValidationViolation.CODE_OUT_OF_RANGE));
        assertTrue(codes.contains(ValidationViolation.CODE_INVALID_TYPE));
        assertTrue(codes.contains(ValidationViolation.CODE_INVALID_ENUM_VALUE));
    }

    @Test
    void validateOrThrowCarriesFullReportAndFormattedMessage() {
        ConfigSchemaValidator validator = ConfigSchemaValidator.builder()
                .requireInt("db.pool", 1, 100)
                .requireUrl("db.url")
                .build();

        ConfigSchemaValidationException ex = assertThrows(
                ConfigSchemaValidationException.class,
                () -> validator.validateOrThrow(Map.of("db.pool", "abc")));

        assertEquals(2, ex.report().violations().size());
        assertTrue(ex.getMessage().contains("db.pool"));
        assertTrue(ex.getMessage().contains("db.url"));
    }

    @Test
    void optionalKeysPassWhenMissingButAreValidatedWhenPresent() {
        ConfigSchemaValidator validator = ConfigSchemaValidator.builder()
                .rule(ConfigKeyRule.builder("metrics.port", ConfigValueType.INT)
                        .optional()
                        .range(1024, 65535)
                        .build())
                .build();

        assertTrue(validator.validate(Map.of()).isValid());
        assertTrue(validator.validate(Map.of("metrics.port", "  ")).isValid());
        assertTrue(validator.validate(Map.of("metrics.port", "9090")).isValid());

        ValidationReport bad = validator.validate(Map.of("metrics.port", "70000"));
        assertFalse(bad.isValid());
        assertEquals(ValidationViolation.CODE_OUT_OF_RANGE, bad.violations().get(0).code());
    }

    @Test
    void numericBoundsAreInclusiveAndDetectOverflow() {
        ConfigSchemaValidator validator = ConfigSchemaValidator.builder()
                .requireInt("threads", 1, 64)
                .requireLong("quota", 0L, 1000L)
                .build();

        assertTrue(validator.validate(Map.of("threads", "1", "quota", "0")).isValid());
        assertTrue(validator.validate(Map.of("threads", "64", "quota", "1000")).isValid());

        ValidationReport overflow = validator.validate(Map.of("threads", "9999999999999", "quota", "-1"));
        assertEquals(2, overflow.violations().size());
        assertEquals(ValidationViolation.CODE_INVALID_TYPE, overflow.violations().get(0).code());
        assertEquals(ValidationViolation.CODE_OUT_OF_RANGE, overflow.violations().get(1).code());
    }

    @Test
    void failOnUnknownKeysAndInvalidRuleRejection() {
        ConfigSchemaValidator validator = ConfigSchemaValidator.builder()
                .requireString("app.name")
                .failOnUnknownKeys(true)
                .build();

        ValidationReport report = validator.validate(Map.of("app.name", "billing", "typo.key", "123"));
        assertFalse(report.isValid());
        assertEquals(1, report.violations().size());
        assertEquals(ValidationViolation.CODE_UNKNOWN_KEY, report.violations().get(0).code());

        assertThrows(IllegalArgumentException.class, () ->
                ConfigKeyRule.builder("bad", ConfigValueType.INT).range(10, 5).build());
        assertThrows(IllegalArgumentException.class, () ->
                ConfigKeyRule.builder("bad", ConfigValueType.STRING).min(1).build());
    }
}
