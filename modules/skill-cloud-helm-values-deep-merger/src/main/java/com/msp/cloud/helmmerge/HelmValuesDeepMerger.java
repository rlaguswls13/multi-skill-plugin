package com.msp.cloud.helmmerge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Implements Helm's {@code values.yaml} merge semantics: recursively merges nested maps,
 * replaces lists/scalars wholesale, and deletes keys when an override explicitly maps them to {@code null}.
 */
public final class HelmValuesDeepMerger {

    private HelmValuesDeepMerger() {}

    @SafeVarargs
    public static Map<String, Object> mergeAll(Map<String, Object>... layers) {
        Objects.requireNonNull(layers, "layers");
        Map<String, Object> acc = new LinkedHashMap<>();
        for (Map<String, Object> layer : layers) {
            if (layer != null) acc = merge(acc, layer);
        }
        return acc;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> merge(Map<String, Object> base, Map<String, Object> override) {
        Objects.requireNonNull(base, "base");
        Objects.requireNonNull(override, "override");
        Map<String, Object> result = deepCopyMap(base);
        for (Map.Entry<String, Object> e : override.entrySet()) {
            String key = e.getKey();
            Object overVal = e.getValue();
            if (overVal == null) {
                result.remove(key); // Helm convention: null deletes the key
            } else if (overVal instanceof Map<?, ?> overMap && result.get(key) instanceof Map<?, ?> baseMap) {
                result.put(key, merge((Map<String, Object>) baseMap, (Map<String, Object>) overMap));
            } else {
                result.put(key, deepCopyValue(overVal));
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> deepCopyMap(Map<String, Object> map) {
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : map.entrySet()) {
            copy.put(e.getKey(), deepCopyValue(e.getValue()));
        }
        return copy;
    }

    @SuppressWarnings("unchecked")
    private static Object deepCopyValue(Object v) {
        if (v instanceof Map<?, ?> m) return deepCopyMap((Map<String, Object>) m);
        if (v instanceof List<?> l) {
            List<Object> copy = new ArrayList<>(l.size());
            for (Object item : l) copy.add(deepCopyValue(item));
            return copy;
        }
        return v;
    }
}
