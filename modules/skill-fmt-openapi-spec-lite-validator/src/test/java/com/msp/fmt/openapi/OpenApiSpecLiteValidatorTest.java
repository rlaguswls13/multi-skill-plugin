package com.msp.fmt.openapi;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiSpecLiteValidatorTest {

    @Test
    void validatesWellFormedOpenApi3Spec() {
        Map<String, Object> spec = Map.of(
                "openapi", "3.0.3",
                "info", Map.of("title", "Orders API", "version", "1.0.0"),
                "paths", Map.of(
                        "/orders", Map.of(
                                "get", Map.of("operationId", "listOrders", "responses", Map.of("200", Map.of()))
                        )
                )
        );
        var report = OpenApiSpecLiteValidator.validate(spec);
        assertTrue(report.valid(), "Unexpected errors: " + report.errors());
    }

    @Test
    void detectsDuplicateOperationIdAndMissingSlash() {
        Map<String, Object> spec = Map.of(
                "openapi", "3.1.0",
                "info", Map.of("title", "API", "version", "1.0"),
                "paths", Map.of(
                        "orders", Map.of(
                                "get", Map.of("operationId", "dup", "responses", Map.of("200", Map.of())),
                                "post", Map.of("operationId", "dup")
                        )
                )
        );
        var report = OpenApiSpecLiteValidator.validate(spec);
        assertFalse(report.valid());
        assertTrue(report.errors().size() >= 3);
    }

    @Test
    void rejectsEmptySpec() {
        assertFalse(OpenApiSpecLiteValidator.validate(Map.of()).valid());
    }
}
