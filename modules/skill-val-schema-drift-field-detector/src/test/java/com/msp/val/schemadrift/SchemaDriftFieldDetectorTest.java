package com.msp.val.schemadrift;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SchemaDriftFieldDetectorTest {

    @Test
    void detectsMissingRequiredTypeMismatchAndUnexpectedField() {
        var schema = Map.of(
                "id", new SchemaDriftFieldDetector.FieldSpec(SchemaDriftFieldDetector.FieldType.NUMBER, true),
                "name", new SchemaDriftFieldDetector.FieldSpec(SchemaDriftFieldDetector.FieldType.STRING, true));
        var payload = Map.of("id", "not-a-number", "extra", true);

        var findings = SchemaDriftFieldDetector.detect(schema, payload);
        assertEquals(3, findings.size());
        assertTrue(findings.stream().anyMatch(f -> f.kind() == SchemaDriftFieldDetector.DriftKind.TYPE_MISMATCH));
        assertTrue(findings.stream().anyMatch(f -> f.kind() == SchemaDriftFieldDetector.DriftKind.MISSING_REQUIRED));
        assertTrue(findings.stream().anyMatch(f -> f.kind() == SchemaDriftFieldDetector.DriftKind.UNEXPECTED_FIELD));
    }

    @Test
    void returnsEmptyFindingsForConformingPayload() {
        var schema = Map.of("id", new SchemaDriftFieldDetector.FieldSpec(SchemaDriftFieldDetector.FieldType.NUMBER, true));
        assertTrue(SchemaDriftFieldDetector.detect(schema, Map.of("id", 42)).isEmpty());
    }

    @Test
    void infersArrayAndObjectTypes() {
        assertEquals(SchemaDriftFieldDetector.FieldType.ARRAY, SchemaDriftFieldDetector.inferType(java.util.List.of(1)));
        assertEquals(SchemaDriftFieldDetector.FieldType.OBJECT, SchemaDriftFieldDetector.inferType(Map.of()));
    }
}
