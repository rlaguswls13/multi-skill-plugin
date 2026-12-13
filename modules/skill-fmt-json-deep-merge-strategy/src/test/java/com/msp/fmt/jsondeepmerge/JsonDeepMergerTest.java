package com.msp.fmt.jsondeepmerge;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonDeepMergerTest {

    private static Map<String, Object> linkedMap(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    @Test
    @SuppressWarnings("unchecked")
    void deepMergesNestedObjectsWithoutMutatingInputs() {
        Map<String, Object> base = linkedMap(
                "service", "billing",
                "db", linkedMap("host", "localhost", "port", 5432, "pool", linkedMap("min", 2, "max", 10))
        );
        Map<String, Object> override = linkedMap(
                "db", linkedMap("host", "db.prod.internal", "pool", linkedMap("max", 50)),
                "region", "ap-northeast-2"
        );

        Map<String, Object> merged = JsonDeepMerger.merge(base, override);
        Map<String, Object> db = (Map<String, Object>) merged.get("db");
        Map<String, Object> pool = (Map<String, Object>) db.get("pool");

        assertEquals("billing", merged.get("service"));
        assertEquals("ap-northeast-2", merged.get("region"));
        assertEquals("db.prod.internal", db.get("host"));
        assertEquals(5432, db.get("port"));
        assertEquals(2, pool.get("min"));
        assertEquals(50, pool.get("max"));

        // Verify base was not mutated
        assertEquals("localhost", ((Map<String, Object>) base.get("db")).get("host"));
    }

    @Test
    void supportsReplaceAndConcatArrayStrategies() {
        Map<String, Object> base = linkedMap("tags", new ArrayList<>(List.of("a", "b")));
        Map<String, Object> override = linkedMap("tags", new ArrayList<>(List.of("b", "c")));

        Map<String, Object> replaced = JsonDeepMerger.merge(
                base, override, DeepMergeOptions.of(ArrayMergeStrategy.REPLACE, NullHandling.OVERWRITE));
        assertEquals(List.of("b", "c"), replaced.get("tags"));

        Map<String, Object> concatenated = JsonDeepMerger.merge(
                base, override, DeepMergeOptions.of(ArrayMergeStrategy.CONCAT, NullHandling.OVERWRITE));
        assertEquals(List.of("a", "b", "b", "c"), concatenated.get("tags"));
    }

    @Test
    void supportsUnionDistinctArrayStrategyIncludingNestedObjects() {
        Map<String, Object> base = linkedMap(
                "roles", List.of("READ", "WRITE"),
                "endpoints", List.of(linkedMap("id", 1, "url", "/a"), linkedMap("id", 2, "url", "/b"))
        );
        Map<String, Object> override = linkedMap(
                "roles", List.of("WRITE", "ADMIN"),
                "endpoints", List.of(linkedMap("id", 2, "url", "/b"), linkedMap("id", 3, "url", "/c"))
        );

        Map<String, Object> merged = JsonDeepMerger.merge(
                base, override, DeepMergeOptions.of(ArrayMergeStrategy.UNION_DISTINCT, NullHandling.OVERWRITE));

        assertEquals(List.of("READ", "WRITE", "ADMIN"), merged.get("roles"));
        assertEquals(3, ((List<?>) merged.get("endpoints")).size());
    }

    @Test
    @SuppressWarnings("unchecked")
    void supportsMergeByIndexArrayStrategyForObjectArrays() {
        Map<String, Object> base = linkedMap(
                "nodes", List.of(
                        linkedMap("name", "node-1", "cpu", 4),
                        linkedMap("name", "node-2", "cpu", 4)
                )
        );
        Map<String, Object> override = linkedMap(
                "nodes", List.of(
                        linkedMap("cpu", 8, "zone", "az-a")
                )
        );

        Map<String, Object> merged = JsonDeepMerger.merge(
                base, override, DeepMergeOptions.of(ArrayMergeStrategy.MERGE_BY_INDEX, NullHandling.OVERWRITE));

        List<Map<String, Object>> nodes = (List<Map<String, Object>>) merged.get("nodes");
        assertEquals(2, nodes.size());
        assertEquals(linkedMap("name", "node-1", "cpu", 8, "zone", "az-a"), nodes.get(0));
        assertEquals(linkedMap("name", "node-2", "cpu", 4), nodes.get(1));
    }

    @Test
    void supportsOverwriteIgnoreAndDeleteNullHandlingPolicies() {
        Map<String, Object> base = linkedMap("a", 1, "b", 2);
        Map<String, Object> override = linkedMap("a", null, "c", null);

        Map<String, Object> overwrite = JsonDeepMerger.merge(
                base, override, DeepMergeOptions.of(ArrayMergeStrategy.REPLACE, NullHandling.OVERWRITE));
        assertTrue(overwrite.containsKey("a"));
        assertNull(overwrite.get("a"));
        assertTrue(overwrite.containsKey("c"));
        assertNull(overwrite.get("c"));

        Map<String, Object> ignored = JsonDeepMerger.merge(
                base, override, DeepMergeOptions.of(ArrayMergeStrategy.REPLACE, NullHandling.IGNORE_NULL));
        assertEquals(1, ignored.get("a"));
        assertEquals(2, ignored.get("b"));
        assertFalse(ignored.containsKey("c"));

        Map<String, Object> deleted = JsonDeepMerger.merge(
                base, override, DeepMergeOptions.of(ArrayMergeStrategy.REPLACE, NullHandling.DELETE_KEY));
        assertFalse(deleted.containsKey("a"));
        assertEquals(2, deleted.get("b"));
        assertFalse(deleted.containsKey("c"));
    }

    @Test
    void foldsMultipleLayersWithMergeAll() {
        Map<String, Object> defaults = linkedMap("env", "default", "flags", List.of("f1"));
        Map<String, Object> staging = linkedMap("env", "staging", "flags", List.of("f2"));
        Map<String, Object> prod = linkedMap("env", "prod", "flags", List.of("f1", "f3"));

        Map<String, Object> merged = JsonDeepMerger.mergeAll(
                List.of(defaults, staging, prod),
                DeepMergeOptions.of(ArrayMergeStrategy.UNION_DISTINCT, NullHandling.IGNORE_NULL));

        assertEquals("prod", merged.get("env"));
        assertEquals(List.of("f1", "f2", "f3"), merged.get("flags"));
    }

    @Test
    void mergesRawJsonStringsAndRejectsMalformedJson() {
        String base = "{\"app\":\"core\",\"tags\":[\"v1\",\"v2\"],\"legacy\":true}";
        String override = "{\"tags\":[\"v2\",\"v3\"],\"legacy\":null}";

        String merged = JsonDeepMerger.mergeJson(
                base, override,
                DeepMergeOptions.of(ArrayMergeStrategy.UNION_DISTINCT, NullHandling.DELETE_KEY));
        assertEquals("{\"app\":\"core\",\"tags\":[\"v1\",\"v2\",\"v3\"]}", merged);

        assertThrows(JsonDeepMergeException.class, () ->
                JsonDeepMerger.mergeJson("{invalid", "{}", DeepMergeOptions.defaults()));
        assertThrows(JsonDeepMergeException.class, () ->
                JsonDeepMerger.mergeJson("[1,2]", "{}", DeepMergeOptions.defaults()));
    }
}
