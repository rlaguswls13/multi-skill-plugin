package com.msp.fmt.jsonschemagen;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonSchemaGeneratorTest {

    @Test
    @SuppressWarnings("unchecked")
    void infersSchemaFromSingleObjectSample() {
        Map<String, Object> sample = new LinkedHashMap<>();
        sample.put("id", 101L);
        sample.put("name", "Alice");
        sample.put("active", true);
        sample.put("tags", List.of("admin", "ops"));

        Map<String, Object> schema = JsonSchemaGenerator.generate(sample);
        assertEquals(JsonSchemaGenerator.DRAFT_2020_12, schema.get("$schema"));
        assertEquals("object", schema.get("type"));
        assertEquals(List.of("id", "name", "active", "tags"), schema.get("required"));

        Map<String, Object> props = (Map<String, Object>) schema.get("properties");
        assertEquals(Map.of("type", "integer"), props.get("id"));
        assertEquals(Map.of("type", "string"), props.get("name"));
        assertEquals(Map.of("type", "boolean"), props.get("active"));
        assertEquals(Map.of("type", "array", "items", Map.of("type", "string")), props.get("tags"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void computesRequiredIntersectionAndNullableAcrossMultipleSamples() {
        Map<String, Object> s1 = new LinkedHashMap<>();
        s1.put("id", 1);
        s1.put("nickname", "ally");
        s1.put("email", "a@example.com");

        Map<String, Object> s2 = new LinkedHashMap<>();
        s2.put("id", 2);
        s2.put("nickname", null);

        Map<String, Object> schema = JsonSchemaGenerator.generate(List.of(s1, s2));
        assertEquals(List.of("id", "nickname"), schema.get("required"));

        Map<String, Object> props = (Map<String, Object>) schema.get("properties");
        Map<String, Object> nickSchema = (Map<String, Object>) props.get("nickname");
        assertEquals(List.of("string", "null"), nickSchema.get("type"));
        assertEquals(true, nickSchema.get("nullable"));
        assertEquals(Map.of("type", "string"), props.get("email"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void widensIntegerAndNumberToNumber() {
        Map<String, Object> s1 = Map.of("price", 10);
        Map<String, Object> s2 = Map.of("price", 12.5);

        Map<String, Object> schema = JsonSchemaGenerator.generate(List.of(s1, s2));
        Map<String, Object> props = (Map<String, Object>) schema.get("properties");
        assertEquals(Map.of("type", "number"), props.get("price"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void mergesNestedArrayOfObjectsAndEmptyArrays() {
        Map<String, Object> item1 = new LinkedHashMap<>();
        item1.put("sku", "A1");
        item1.put("qty", 2);
        Map<String, Object> item2 = new LinkedHashMap<>();
        item2.put("sku", "B2");
        item2.put("qty", 1);
        item2.put("coupon", "SAVE10");
        Map<String, Object> order1 = new LinkedHashMap<>();
        order1.put("items", List.of(item1, item2));
        order1.put("notes", List.of());

        Map<String, Object> schema = JsonSchemaGenerator.generate(order1);
        Map<String, Object> props = (Map<String, Object>) schema.get("properties");

        Map<String, Object> itemsField = (Map<String, Object>) props.get("items");
        Map<String, Object> itemSchema = (Map<String, Object>) itemsField.get("items");
        assertEquals("object", itemSchema.get("type"));
        assertEquals(List.of("sku", "qty"), itemSchema.get("required"));

        Map<String, Object> notesField = (Map<String, Object>) props.get("notes");
        assertEquals(Map.of(), notesField.get("items"));
    }

    @Test
    void respectsCustomSchemaOptions() {
        Map<String, Object> sample = Map.of("code", "OK");
        Map<String, Object> schema = JsonSchemaGenerator.generate(
                List.of(sample), SchemaOptions.strict("HealthResponse"));
        assertEquals("HealthResponse", schema.get("title"));
        assertEquals(Boolean.FALSE, schema.get("additionalProperties"));
        assertEquals(JsonSchemaGenerator.DRAFT_2020_12, schema.get("$schema"));
    }

    @Test
    void rejectsEmptySampleListAndUnsupportedTypes() {
        assertThrows(IllegalArgumentException.class, () -> JsonSchemaGenerator.generate(List.of()));
        assertThrows(IllegalArgumentException.class, () -> JsonSchemaGenerator.generate(new Object()));
    }
}
