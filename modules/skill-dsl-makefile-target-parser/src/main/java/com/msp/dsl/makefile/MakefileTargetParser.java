package com.msp.dsl.makefile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java 21 Makefile target, prerequisite, recipe, and .PHONY rule parser.
 */
public final class MakefileTargetParser {

    public record TargetRule(String name, List<String> prerequisites, List<String> recipes, boolean phony) {
    }

    public record ParsedMakefile(Set<String> phonyTargets, Map<String, TargetRule> targets) {
    }

    private MakefileTargetParser() {
    }

    public static ParsedMakefile parse(String content) {
        Objects.requireNonNull(content, "content must not be null");
        Set<String> phony = new LinkedHashSet<>();
        Map<String, List<String>> prereqMap = new LinkedHashMap<>();
        Map<String, List<String>> recipeMap = new LinkedHashMap<>();
        String currentTarget = null;

        for (String line : content.replace("\r\n", "\n").split("\n")) {
            if (line.isBlank() || line.trim().startsWith("#")) {
                continue;
            }
            if (line.startsWith("\t") && currentTarget != null) {
                recipeMap.computeIfAbsent(currentTarget, k -> new ArrayList<>()).add(line.substring(1).trim());
                continue;
            }
            int colon = line.indexOf(':');
            boolean isColonEquals = colon > 0 && colon + 1 < line.length() && line.charAt(colon + 1) == '=';
            if (colon > 0 && !isColonEquals && !line.substring(0, colon).contains("=")) {
                String left = line.substring(0, colon).trim();
                String right = line.substring(colon + 1).trim();
                List<String> deps = right.isEmpty() ? List.of() : List.of(right.split("\\s+"));
                if (".PHONY".equals(left)) {
                    phony.addAll(deps);
                    currentTarget = null;
                } else {
                    currentTarget = left;
                    prereqMap.put(left, deps);
                    recipeMap.computeIfAbsent(left, k -> new ArrayList<>());
                }
            }
        }

        Map<String, TargetRule> rules = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : prereqMap.entrySet()) {
            String name = e.getKey();
            rules.put(name, new TargetRule(
                    name,
                    List.copyOf(e.getValue()),
                    List.copyOf(recipeMap.getOrDefault(name, List.of())),
                    phony.contains(name)));
        }
        return new ParsedMakefile(Collections.unmodifiableSet(phony), Collections.unmodifiableMap(rules));
    }
}
