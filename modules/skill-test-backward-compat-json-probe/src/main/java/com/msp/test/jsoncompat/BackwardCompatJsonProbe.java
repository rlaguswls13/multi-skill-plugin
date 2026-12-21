package com.msp.test.jsoncompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java Backward-Compatibility JSON Map Contract Probe.
 * Recursively compares a baseline JSON-object Map against a candidate payload and flags
 * removed fields or incompatible JSON value types as breaking changes.
 */
public final class BackwardCompatJsonProbe {

    public record CompatReport(boolean compatible, List<String> breakingChanges, List<String> additiveChanges) {}

    private BackwardCompatJsonProbe() {
    }

    public static CompatReport check(Map<String, ?> baseline, Map<String, ?> candidate) {
        Objects.requireNonNull(baseline, "baseline");
        Objects.requireNonNull(candidate, "candidate");
        List<String> breaking = new ArrayList<>();
        List<String> additive = new ArrayList<>();
        compareMaps("$", baseline, candidate, breaking, additive);
        return new CompatReport(breaking.isEmpty(), List.copyOf(breaking), List.copyOf(additive));
    }

    @SuppressWarnings("unchecked")
    private static void compareMaps(
            String path,
            Map<String, ?> base,
            Map<String, ?> cand,
            List<String> breaking,
            List<String> additive
    ) {
        for (var e : base.entrySet()) {
            String key = e.getKey();
            String childPath = path + "." + key;
            if (!cand.containsKey(key)) {
                breaking.add("Removed field: " + childPath);
                continue;
            }
            Object oldVal = e.getValue();
            Object newVal = cand.get(key);
            String oldKind = jsonKind(oldVal);
            String newKind = jsonKind(newVal);
            if (!oldKind.equals(newKind)) {
                breaking.add("Type changed at " + childPath + ": " + oldKind + " -> " + newKind);
            } else if ("object".equals(oldKind)) {
                compareMaps(childPath, (Map<String, ?>) oldVal, (Map<String, ?>) newVal, breaking, additive);
            }
        }
        for (String key : cand.keySet()) {
            if (!base.containsKey(key)) {
                additive.add("Added field: " + path + "." + key);
            }
        }
    }

    private static String jsonKind(Object v) {
        if (v == null) return "null";
        if (v instanceof String) return "string";
        if (v instanceof Number) return "number";
        if (v instanceof Boolean) return "boolean";
        if (v instanceof Map<?, ?>) return "object";
        if (v instanceof List<?>) return "array";
        return v.getClass().getSimpleName();
    }
}
