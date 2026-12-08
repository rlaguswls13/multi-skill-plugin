package com.msp.fmt.jsonmerge;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonMergePatchTest {

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            map.put((String) kv[i], kv[i + 1]);
        }
        return map;
    }

    @Test
    void appliesRfc7396Section3Example() {
        Map<String, Object> target = mapOf(
                "title", "Goodbye!",
                "author", mapOf(
                        "givenName", "John",
                        "familyName", "Doe"
                ),
                "tags", List.of("example", "sample"),
                "content", "This will be unchanged"
        );

        Map<String, Object> patch = mapOf(
                "title", "Hello!",
                "phoneNumber", "+01-123-456-7890",
                "author", mapOf("familyName", null),
                "tags", List.of("example")
        );

        Map<String, Object> merged = JsonMergePatch.applyMap(target, patch);

        assertEquals("Hello!", merged.get("title"));
        assertEquals("+01-123-456-7890", merged.get("phoneNumber"));
        assertEquals(mapOf("givenName", "John"), merged.get("author"));
        assertEquals(List.of("example"), merged.get("tags"));
        assertEquals("This will be unchanged", merged.get("content"));
    }

    @Test
    void replacesArraysAtomically() {
        Map<String, Object> target = mapOf("items", List.of(1, 2, 3));
        Map<String, Object> patch = mapOf("items", List.of("replaced"));

        Map<String, Object> merged = JsonMergePatch.applyMap(target, patch);
        assertEquals(List.of("replaced"), merged.get("items"));
    }

    @Test
    void handlesNonObjectTargetAndNonObjectPatchPerRfc7396AppendixA() {
        // Non-object target with object patch -> target treated as {}
        Object res1 = JsonMergePatch.apply(List.of(1, 2), mapOf("a", "b", "c", null));
        assertEquals(mapOf("a", "b"), res1);

        // Object target with non-object patch -> replaced completely
        Object res2 = JsonMergePatch.apply(mapOf("a", "b"), List.of("c"));
        assertEquals(List.of("c"), res2);

        // Null patch replaces target with null
        assertNull(JsonMergePatch.apply(mapOf("a", "b"), null));
    }

    @Test
    void doesNotMutateInputTargetOrPatch() {
        List<Object> originalList = new ArrayList<>(List.of("x", "y"));
        Map<String, Object> target = mapOf("nested", mapOf("a", 1), "list", originalList);
        Map<String, Object> patch = mapOf("nested", mapOf("b", 2), "list", List.of("z"));

        Map<String, Object> result = JsonMergePatch.applyMap(target, patch);
        assertEquals(mapOf("a", 1), target.get("nested"));
        assertEquals(List.of("x", "y"), target.get("list"));
        assertEquals(mapOf("a", 1, "b", 2), result.get("nested"));
    }

    @Test
    void generatesMinimalDiffAndRoundTrips() {
        Map<String, Object> source = mapOf(
                "name", "service-a",
                "replicas", 2,
                "env", mapOf("LOG_LEVEL", "INFO", "OLD_KEY", "remove-me"),
                "ports", List.of(8080, 8081)
        );
        Map<String, Object> target = mapOf(
                "name", "service-a",
                "replicas", 4,
                "env", mapOf("LOG_LEVEL", "DEBUG", "NEW_KEY", "added"),
                "ports", List.of(8080)
        );

        Map<String, Object> patch = JsonMergePatch.diffMap(source, target);

        assertFalse(patch.containsKey("name")); // unchanged key omitted
        assertEquals(4, patch.get("replicas"));
        assertEquals(mapOf("OLD_KEY", null, "LOG_LEVEL", "DEBUG", "NEW_KEY", "added"), patch.get("env"));
        assertEquals(List.of(8080), patch.get("ports"));

        Map<String, Object> reconstructed = JsonMergePatch.applyMap(source, patch);
        assertEquals(target, reconstructed);
    }

    @Test
    void rejectsExplicitNullValuesInDiffTarget() {
        Map<String, Object> source = mapOf("a", 1);
        Map<String, Object> targetWithNull = mapOf("a", null);
        assertThrows(IllegalArgumentException.class, () -> JsonMergePatch.diffMap(source, targetWithNull));
    }
}
