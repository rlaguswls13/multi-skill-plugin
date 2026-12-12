package com.msp.fmt.jsontransform;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Zero-dependency declarative spec-based Jolt-lite JSON transformer in pure Java 21.
 *
 * <p>Operates immutably on nested {@link Map}/{@link List} structures supporting:
 * <ul>
 *   <li>{@code shift}: path renaming, nesting/unnesting, multi-target fan-out, list append ({@code items[]}), indexed list ({@code items[0]}), and wildcard ({@code *}) traversal</li>
 *   <li>{@code default}: recursive fallback value injection for missing or {@code null} keys (including {@code *} for list elements)</li>
 *   <li>{@code remove}: recursive field removal (including {@code *} for list elements)</li>
 * </ul>
 */
public final class JsonTransformer {

    private JsonTransformer() {
    }

    /**
     * Executes a {@link TransformSpec} pipeline on {@code input} without mutating the input.
     */
    public static Object transform(Object input, TransformSpec spec) {
        Objects.requireNonNull(spec, "spec must not be null");
        Object current = deepCopy(input);
        for (TransformOperation op : spec.operations()) {
            current = switch (op.type()) {
                case SHIFT -> shiftInternal(current, op.spec());
                case DEFAULT -> applyDefaultsInternal(current, op.spec());
                case REMOVE -> removeInternal(current, op.spec());
            };
        }
        return current;
    }

    /**
     * Executes a Jolt-style list of operation maps on {@code input} without mutating the input.
     */
    public static Object transform(Object input, List<Map<String, Object>> specList) {
        return transform(input, TransformSpec.fromList(specList));
    }

    /**
     * Runs a standalone {@code shift} operation on a {@link Map} input.
     */
    public static Map<String, Object> shift(Map<String, Object> input, Map<String, Object> shiftSpec) {
        Objects.requireNonNull(input, "input must not be null");
        Objects.requireNonNull(shiftSpec, "shiftSpec must not be null");
        return shiftInternal(deepCopy(input), shiftSpec);
    }

    /**
     * Runs a standalone {@code default} operation without mutating {@code input}.
     */
    public static Object applyDefaults(Object input, Map<String, Object> defaultSpec) {
        Objects.requireNonNull(defaultSpec, "defaultSpec must not be null");
        return applyDefaultsInternal(deepCopy(input), defaultSpec);
    }

    /**
     * Runs a standalone {@code remove} operation without mutating {@code input}.
     */
    public static Object remove(Object input, Map<String, Object> removeSpec) {
        Objects.requireNonNull(removeSpec, "removeSpec must not be null");
        return removeInternal(deepCopy(input), removeSpec);
    }

    // --- SHIFT ---

    private static Map<String, Object> shiftInternal(Object input, Map<String, Object> shiftSpec) {
        Map<String, Object> output = new LinkedHashMap<>();
        if (input == null) {
            return output;
        }
        applyShift(input, shiftSpec, output, null);
        return output;
    }

    @SuppressWarnings("unchecked")
    private static void applyShift(Object source, Map<String, Object> spec, Map<String, Object> output, String wildcardToken) {
        if (source instanceof Map<?, ?> srcMap) {
            for (Map.Entry<String, Object> specEntry : spec.entrySet()) {
                String specKey = specEntry.getKey();
                Object specVal = specEntry.getValue();
                if ("*".equals(specKey)) {
                    for (Map.Entry<?, ?> entry : srcMap.entrySet()) {
                        String keyStr = String.valueOf(entry.getKey());
                        if (!spec.containsKey(keyStr)) {
                            routeShiftTarget(entry.getValue(), specVal, output, keyStr);
                        }
                    }
                } else if (srcMap.containsKey(specKey)) {
                    routeShiftTarget(srcMap.get(specKey), specVal, output, wildcardToken);
                }
            }
        } else if (source instanceof List<?> srcList) {
            for (Map.Entry<String, Object> specEntry : spec.entrySet()) {
                String specKey = specEntry.getKey();
                Object specVal = specEntry.getValue();
                if ("*".equals(specKey)) {
                    for (int i = 0; i < srcList.size(); i++) {
                        routeShiftTarget(srcList.get(i), specVal, output, String.valueOf(i));
                    }
                } else {
                    int idx = parseNonNegativeIndex(specKey);
                    if (idx >= 0 && idx < srcList.size()) {
                        routeShiftTarget(srcList.get(idx), specVal, output, String.valueOf(idx));
                    }
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void routeShiftTarget(Object value, Object specVal, Map<String, Object> output, String wildcardToken) {
        if (specVal instanceof String targetPath) {
            writeToTargetPath(output, resolveWildcard(targetPath, wildcardToken), deepCopy(value));
        } else if (specVal instanceof List<?> targets) {
            for (Object t : targets) {
                if (!(t instanceof String targetPath)) {
                    throw new TransformException("Shift target list must contain only string paths");
                }
                writeToTargetPath(output, resolveWildcard(targetPath, wildcardToken), deepCopy(value));
            }
        } else if (specVal instanceof Map<?, ?> childSpec) {
            if (value instanceof Map<?, ?> || value instanceof List<?>) {
                applyShift(value, (Map<String, Object>) childSpec, output, wildcardToken);
            }
        } else {
            throw new TransformException("Unsupported shift spec target: " + specVal);
        }
    }

    private static String resolveWildcard(String targetPath, String wildcardToken) {
        if (wildcardToken == null || !targetPath.contains("&")) {
            return targetPath;
        }
        return targetPath.replace("&", wildcardToken);
    }

    @SuppressWarnings("unchecked")
    private static void writeToTargetPath(Map<String, Object> root, String path, Object value) {
        if (path == null || path.isBlank()) {
            throw new TransformException("Shift target path must not be blank");
        }
        String[] segments = path.split("\\.");
        Map<String, Object> current = root;
        for (int i = 0; i < segments.length; i++) {
            String seg = segments[i];
            boolean isLast = (i == segments.length - 1);

            int bracketIdx = seg.indexOf('[');
            if (bracketIdx >= 0) {
                if (!seg.endsWith("]")) {
                    throw new TransformException("Malformed array segment in path: '" + seg + "'");
                }
                String fieldName = seg.substring(0, bracketIdx);
                String indexStr = seg.substring(bracketIdx + 1, seg.length() - 1);
                List<Object> list = (List<Object>) current.computeIfAbsent(fieldName, k -> new ArrayList<>());

                if (indexStr.isEmpty()) {
                    // Append mode: field[]
                    if (isLast) {
                        list.add(value);
                        return;
                    }
                    Map<String, Object> nextObj = new LinkedHashMap<>();
                    list.add(nextObj);
                    current = nextObj;
                } else {
                    int idx = parseNonNegativeIndex(indexStr);
                    if (idx < 0) {
                        throw new TransformException("Invalid array index in shift path: '" + seg + "'");
                    }
                    while (list.size() <= idx) {
                        list.add(null);
                    }
                    if (isLast) {
                        list.set(idx, value);
                        return;
                    }
                    Object existing = list.get(idx);
                    if (existing instanceof Map<?, ?> map) {
                        current = (Map<String, Object>) map;
                    } else {
                        Map<String, Object> nextObj = new LinkedHashMap<>();
                        list.set(idx, nextObj);
                        current = nextObj;
                    }
                }
            } else {
                if (isLast) {
                    current.put(seg, value);
                    return;
                }
                Object existing = current.get(seg);
                if (existing instanceof Map<?, ?> map) {
                    current = (Map<String, Object>) map;
                } else {
                    Map<String, Object> nextObj = new LinkedHashMap<>();
                    current.put(seg, nextObj);
                    current = nextObj;
                }
            }
        }
    }

    // --- DEFAULT ---

    @SuppressWarnings("unchecked")
    private static Object applyDefaultsInternal(Object target, Map<String, Object> defaultSpec) {
        if (target instanceof Map<?, ?> rawMap) {
            Map<String, Object> map = (Map<String, Object>) rawMap;
            for (Map.Entry<String, Object> entry : defaultSpec.entrySet()) {
                String key = entry.getKey();
                Object defVal = entry.getValue();
                if (!map.containsKey(key) || map.get(key) == null) {
                    map.put(key, deepCopy(defVal));
                } else if (defVal instanceof Map<?, ?> defChild) {
                    Object existing = map.get(key);
                    if (existing instanceof Map<?, ?> || existing instanceof List<?>) {
                        applyDefaultsInternal(existing, (Map<String, Object>) defChild);
                    }
                }
            }
            return map;
        }
        if (target instanceof List<?> rawList && defaultSpec.containsKey("*")) {
            Object starSpec = defaultSpec.get("*");
            if (starSpec instanceof Map<?, ?> starMap) {
                for (Object elem : rawList) {
                    if (elem instanceof Map<?, ?> || elem instanceof List<?>) {
                        applyDefaultsInternal(elem, (Map<String, Object>) starMap);
                    }
                }
            }
        }
        return target;
    }

    // --- REMOVE ---

    @SuppressWarnings("unchecked")
    private static Object removeInternal(Object target, Map<String, Object> removeSpec) {
        if (target instanceof Map<?, ?> rawMap) {
            Map<String, Object> map = (Map<String, Object>) rawMap;
            for (Map.Entry<String, Object> entry : removeSpec.entrySet()) {
                String key = entry.getKey();
                Object specVal = entry.getValue();
                if (specVal == null || Boolean.TRUE.equals(specVal) || "".equals(specVal)) {
                    map.remove(key);
                } else if (specVal instanceof Map<?, ?> childSpec) {
                    Object existing = map.get(key);
                    if (existing instanceof Map<?, ?> || existing instanceof List<?>) {
                        removeInternal(existing, (Map<String, Object>) childSpec);
                    }
                }
            }
            return map;
        }
        if (target instanceof List<?> rawList && removeSpec.containsKey("*")) {
            Object starSpec = removeSpec.get("*");
            if (starSpec instanceof Map<?, ?> starMap) {
                for (Object elem : rawList) {
                    if (elem instanceof Map<?, ?> || elem instanceof List<?>) {
                        removeInternal(elem, (Map<String, Object>) starMap);
                    }
                }
            }
        }
        return target;
    }

    // --- Helpers ---

    private static int parseNonNegativeIndex(String s) {
        try {
            int idx = Integer.parseInt(s);
            return idx >= 0 ? idx : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static Object deepCopy(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                copy.put(String.valueOf(entry.getKey()), deepCopy(entry.getValue()));
            }
            return copy;
        }
        if (value instanceof List<?> list) {
            List<Object> copy = new ArrayList<>(list.size());
            for (Object elem : list) {
                copy.add(deepCopy(elem));
            }
            return copy;
        }
        return value;
    }
}
