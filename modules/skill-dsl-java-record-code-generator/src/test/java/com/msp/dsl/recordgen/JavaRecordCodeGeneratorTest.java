package com.msp.dsl.recordgen;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JavaRecordCodeGeneratorTest {

    @Test
    void generatesJavaRecordWithNonNullGuards() {
        String src = JavaRecordCodeGenerator.generate("com.acme.dto", "OrderDto", List.of(
                new JavaRecordCodeGenerator.FieldSpec("String", "id", true),
                new JavaRecordCodeGenerator.FieldSpec("long", "amount", false)
        ));
        assertTrue(src.contains("package com.acme.dto;"));
        assertTrue(src.contains("import java.util.Objects;"));
        assertTrue(src.contains("public record OrderDto("));
        assertTrue(src.contains("Objects.requireNonNull(id, \"id\");"));
    }

    @Test
    void omitsObjectsImportWhenNoNonNullFields() {
        String src = JavaRecordCodeGenerator.generate(null, "Point", List.of(
                new JavaRecordCodeGenerator.FieldSpec("int", "x", false)
        ));
        assertFalse(src.contains("import java.util.Objects;"));
        assertTrue(src.contains("public record Point("));
    }

    @Test
    void rejectsInvalidRecordOrFieldIdentifier() {
        assertThrows(IllegalArgumentException.class,
                () -> JavaRecordCodeGenerator.generate("p", "lowercase", List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new JavaRecordCodeGenerator.FieldSpec("int", "1bad", false));
    }
}
