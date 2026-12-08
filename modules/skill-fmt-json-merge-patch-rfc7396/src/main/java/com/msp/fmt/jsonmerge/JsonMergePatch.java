package com.msp.fmt.jsonmerge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 implementation of RFC 7396 JSON Merge Patch ({@code application/merge-patch+json}).
 * Operates immutably on nested {@code Map<String, Object>} / {@code List<Object>} JSON trees:
 * <ul>
 *   <li>{@code null} patch values delete the corresponding member from target objects.</li>
 *   <li>Arrays ({@link List}) are replaced atomically.</li>
 *   <li>Nested objects ({@link Map}) are merged recursively.</li>
 * </ul>
 */
public final class JsonMergePatch {

    private JsonMergePatch() {
    }

    /**
     * Applies an RFC 7396 merge patch to {@code target} and returns a new merged structure
     * without mutating either input.
     */
    @SuppressWarnings("unchecked")
    public static Object apply(Object target, Object patch) {
        if (!(patch instanceof Map<?, ?> patchMap)) {
            return deepCopy(patch);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        if (target instanceof Map<?, ?> targetMap) {
            for (Map.Entry<?, ?> entry : targetMap.entrySet()) {
                result.put(requireStringKey(entry.getKey()), deepCopy(entry.getValue()));
            }
        }

        for (Map.Entry<?, ?> entry : patchMap.entrySet()) {
            String key = requireStringKey(entry.getKey());
            Object patchValue = entry.getValue();
            if (patchValue == null) {
                result.remove(key);
            } else {
                result.put(key, apply(result.get(key), patchValue));
            }
        }
        return result;
    }

    /**
     * Typed convenience wrapper for applying a merge patch map to a target map.
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> applyMap(Map<String, Object> target, Map<String, Object> patch) {
        Objects.requireNonNull(patch, "patch map must not be null");
        return (Map<String, Object>) apply(target, patch);
    }

    /**
     * Generates a minimal RFC 7396 merge patch {@code P} such that {@code apply(source, P)}
     * produces {@code target}.
     *
     * @throws IllegalArgumentException if {@code target} contains an explicit {@code null} value inside
     *                                  a map (RFC 7396 cannot distinguish setting a member to {@code null}
     *                                  from deleting it).
     */
    public static Object diff(Object source, Object target) {
        if (!(source instanceof Map<?, ?> sourceMap) || !(target instanceof Map<?, ?> targetMap)) {
            validateNoNullMapValues(target);
            return deepCopy(target);
        }

        Map<String, Object> patch = new LinkedHashMap<>();

        // Keys removed in target -> explicit null in patch
        for (Object rawKey : sourceMap.keySet()) {
            String key = requireStringKey(rawKey);
            if (!targetMap.containsKey(key)) {
                patch.put(key, null);
            }
        }

        // Keys added or modified in target
        for (Map.Entry<?, ?> entry : targetMap.entrySet()) {
            String key = requireStringKey(entry.getKey());
            Object targetValue = entry.getValue();
            if (targetValue == null) {
                throw new IllegalArgumentException(
                        "RFC 7396 merge patch cannot represent explicit null value for key '" + key + "'");
            }
            if (!sourceMap.containsKey(key)) {
                validateNoNullMapValues(targetValue);
                patch.put(key, deepCopy(targetValue));
            } else {
                Object sourceValue = sourceMap.get(key);
                if (!Objects.equals(sourceValue, targetValue)) {
                    if (sourceValue instanceof Map<?, ?> && targetValue instanceof Map<?, ?>) {
                        Object nestedDiff = diff(sourceValue, targetValue);
                        patch.put(key, nestedDiff);
                    } else {
                        validateNoNullMapValues(targetValue);
                        patch.put(key, deepCopy(targetValue));
                    }
                }
            }
        }

        return patch;
    }

    /**
     * Typed convenience wrapper for generating a minimal merge patch between two maps.
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> diffMap(Map<String, Object> source, Map<String, Object> target) {
        Objects.requireNonNull(source, "source map must not be null");
        Objects.requireNonNull(target, "target map must not be null");
        return (Map<String, Object>) diff(source, target);
    }

    private static void validateNoNullMapValues(Object value) {
        if (value instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = requireStringKey(entry.getKey());
                if (entry.getValue() == null) {
                    throw new IllegalArgumentException(
                            "RFC 7396 merge patch cannot represent explicit null value for key '" + key + "'");
                }
                validateNoNullMapValues(entry.getValue());
            }
        } else if (value instanceof List<?> list) {
            for (Object item : list) {
                validateNoNullMapValues(item);
            }
        }
    }

    private static Object deepCopy(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                copy.put(requireStringKey(entry.getKey()), deepCopy(entry.getValue()));
            }
            return copy;
        }
        if (value instanceof List<?> list) {
            List<Object> copy = new ArrayList<>(list.size());
            for (Object item : list) {
                copy.add(deepCopy(item));
            }
            return copy;
        }
        return value;
    }

    private static String requireStringKey(Object key) {
        if (!(key instanceof String s)) {
            throw new IllegalArgumentException("JSON object keys must be strings, found: " + key);
        }
        return s;
    }
}
