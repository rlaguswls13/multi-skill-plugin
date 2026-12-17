package com.msp.fmt.swaggerdiff;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java OpenAPI / Swagger endpoint path &amp; method diff checker.
 * Classifies removed paths/methods as breaking changes and added paths/methods as non-breaking.
 */
public final class SwaggerPathDiffChecker {

    public record Endpoint(String method, String path) {
        public String key() {
            return method.toUpperCase() + " " + path;
        }
    }

    public record DiffReport(
            List<Endpoint> added,
            List<Endpoint> removed,
            List<Endpoint> unchanged
    ) {
        public boolean hasBreakingChanges() {
            return !removed.isEmpty();
        }
    }

    private SwaggerPathDiffChecker() {
    }

    public static DiffReport diff(Map<String, Set<String>> beforePathsToMethods, Map<String, Set<String>> afterPathsToMethods) {
        Set<Endpoint> before = flatten(beforePathsToMethods);
        Set<Endpoint> after = flatten(afterPathsToMethods);

        List<Endpoint> added = new ArrayList<>();
        List<Endpoint> removed = new ArrayList<>();
        List<Endpoint> unchanged = new ArrayList<>();

        for (Endpoint ep : before) {
            if (after.contains(ep)) unchanged.add(ep);
            else removed.add(ep);
        }
        for (Endpoint ep : after) {
            if (!before.contains(ep)) added.add(ep);
        }
        return new DiffReport(List.copyOf(added), List.copyOf(removed), List.copyOf(unchanged));
    }

    private static Set<Endpoint> flatten(Map<String, Set<String>> map) {
        Set<Endpoint> set = new LinkedHashSet<>();
        if (map != null) {
            for (var e : map.entrySet()) {
                for (String m : e.getValue()) {
                    set.add(new Endpoint(m.toUpperCase(), e.getKey()));
                }
            }
        }
        return set;
    }
}
