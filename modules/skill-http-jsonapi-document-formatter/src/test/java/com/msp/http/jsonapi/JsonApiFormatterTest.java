package com.msp.http.jsonapi;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonApiFormatterTest {

    @Test
    void formatsSingleResourceWithAttributesAndMeta() {
        Map<String, Object> attrs = new LinkedHashMap<>();
        attrs.put("title", "Hello JSON:API");
        attrs.put("views", 42);
        var res = JsonApiFormatter.ResourceObject.of("articles", "1", attrs);

        String json = JsonApiFormatter.formatSingle(res, Map.of("copyright", "2026"));
        assertTrue(json.contains("\"version\":\"1.1\""));
        assertTrue(json.contains("\"type\":\"articles\",\"id\":\"1\""));
        assertTrue(json.contains("\"attributes\":{\"title\":\"Hello JSON:API\",\"views\":42}"));
        assertTrue(json.contains("\"meta\":{\"copyright\":\"2026\"}"));
    }

    @Test
    void formatsResourceRelationships() {
        var res = new JsonApiFormatter.ResourceObject(
                "articles", "1",
                Map.of("title", "Post"),
                Map.of("author", new JsonApiFormatter.ResourceIdentifier("people", "9")));

        String json = JsonApiFormatter.formatSingle(res, null);
        assertTrue(json.contains("\"relationships\":{\"author\":{\"data\":{\"type\":\"people\",\"id\":\"9\"}}}"));
    }

    @Test
    void formatsCollectionWithPaginationMeta() {
        var r1 = JsonApiFormatter.ResourceObject.of("users", "1", Map.of("name", "Alice"));
        var r2 = JsonApiFormatter.ResourceObject.of("users", "2", Map.of("name", "Bob"));
        String json = JsonApiFormatter.formatCollection(List.of(r1, r2), Map.of("total", 2));

        assertTrue(json.contains("\"data\":[{\"type\":\"users\",\"id\":\"1\""));
        assertTrue(json.contains("\"id\":\"2\""));
        assertTrue(json.contains("\"meta\":{\"total\":2}"));
    }

    @Test
    void formatsErrorDocuments() {
        String json = JsonApiFormatter.formatErrors(List.of(
                new JsonApiFormatter.ErrorObject("422", "INVALID_EMAIL", "Validation Failed", "Email is malformed")
        ));
        assertTrue(json.contains("\"errors\":[{\"status\":\"422\",\"code\":\"INVALID_EMAIL\""));
    }

    @Test
    void rejectsEmptyErrorList() {
        assertThrows(IllegalArgumentException.class, () -> JsonApiFormatter.formatErrors(List.of()));
    }
}
