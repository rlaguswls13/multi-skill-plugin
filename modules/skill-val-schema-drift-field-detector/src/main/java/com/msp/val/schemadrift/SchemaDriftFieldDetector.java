package com.msp.val.schemadrift;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Detects schema drift between an expected field-type specification and incoming event/API
 * payload maps ({@code MISSING_REQUIRED}, {@code UNEXPECTED_FIELD}, {@code TYPE_MISMATCH}).
 */
public final class SchemaDriftFieldDetector {

    public enum FieldType { STRING, NUMBER, BOOLEAN, OBJECT, ARRAY, NULL }

    public enum DriftKind { MISSING_REQUIRED, UNEXPECTED_FIELD, TYPE_MISMATCH }

    public record FieldSpec(FieldType expectedType, boolean required) {}

    public record DriftFinding(String field, DriftKind kind, String detail) {}

    private SchemaDriftFieldDetector() {}

    public static List<DriftFinding> detect(Map<String, FieldSpec> expectedSchema, Map<String, ?> payload) {
        Objects.requireNonNull(expectedSchema, "expectedSchema cannot be null");
        Objects.requireNonNull(payload, "payload cannot be null");
        List<DriftFinding> findings = new ArrayList<>();

        for (var entry : expectedSchema.entrySet()) {
            String field = entry.getKey();
            FieldSpec spec = entry.getValue();
            if (!payload.containsKey(field) || payload.get(field) == null) {
                if (spec.required()) {
                    findings.add(new DriftFinding(field, DriftKind.MISSING_REQUIRED, "Missing required field"));
                }
            } else {
                FieldType actual = inferType(payload.get(field));
                if (actual != spec.expectedType()) {
                    findings.add(new DriftFinding(field, DriftKind.TYPE_MISMATCH,
                            "Expected " + spec.expectedType() + " but got " + actual));
                }
            }
        }
        for (String key : payload.keySet()) {
            if (!expectedSchema.containsKey(key)) {
                findings.add(new DriftFinding(key, DriftKind.UNEXPECTED_FIELD,
                        "Unexpected new field of type " + inferType(payload.get(key))));
            }
        }
        return List.copyOf(findings);
    }

    public static FieldType inferType(Object value) {
        if (value == null) return FieldType.NULL;
        if (value instanceof String) return FieldType.STRING;
        if (value instanceof Number) return FieldType.NUMBER;
        if (value instanceof Boolean) return FieldType.BOOLEAN;
        if (value instanceof Map<?, ?>) return FieldType.OBJECT;
        if (value instanceof List<?> || value.getClass().isArray()) return FieldType.ARRAY;
        return FieldType.OBJECT;
    }
}
