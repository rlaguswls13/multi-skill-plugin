package com.msp.cloud.helmmerge;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HelmValuesDeepMergerTest {

    @Test
    @SuppressWarnings("unchecked")
    void mergesNestedMapsReplacesListsAndDeletesNullKeys() {
        Map<String, Object> base = new LinkedHashMap<>();
        base.put("replicas", 2);
        base.put("image", new LinkedHashMap<>(Map.of("repo", "app", "tag", "1.0", "pullPolicy", "Always")));
        base.put("args", List.of("--a", "--b"));

        Map<String, Object> imgOverride = new LinkedHashMap<>();
        imgOverride.put("tag", "2.0");
        imgOverride.put("pullPolicy", null); // delete key

        Map<String, Object> override = new LinkedHashMap<>();
        override.put("image", imgOverride);
        override.put("args", List.of("--prod"));

        var merged = HelmValuesDeepMerger.merge(base, override);
        assertEquals(2, merged.get("replicas"));
        assertEquals(List.of("--prod"), merged.get("args"));
        Map<String, Object> img = (Map<String, Object>) merged.get("image");
        assertEquals("app", img.get("repo"));
        assertEquals("2.0", img.get("tag"));
        assertFalse(img.containsKey("pullPolicy"));
    }

    @Test
    void mergesMultipleLayersInOrder() {
        var merged = HelmValuesDeepMerger.mergeAll(Map.of("a", 1, "b", 2), Map.of("b", 20), Map.of("c", 3));
        assertEquals(Map.of("a", 1, "b", 20, "c", 3), merged);
    }

    @Test
    void doesNotMutateOriginalBaseMap() {
        Map<String, Object> base = new LinkedHashMap<>(Map.of("k", "v1"));
        HelmValuesDeepMerger.merge(base, Map.of("k", "v2"));
        assertEquals("v1", base.get("k"));
    }
}
