package com.msp.dsl.iniinterp;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 INI parser with ${key} and ${section.key} interpolation and cycle detection.
 */
public final class IniSectionInterpolator {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]+)}");

    private IniSectionInterpolator() {
    }

    public static Map<String, Map<String, String>> parseAndInterpolate(String iniContent) {
        Objects.requireNonNull(iniContent, "iniContent must not be null");
        Map<String, Map<String, String>> raw = new LinkedHashMap<>();
        String section = "default";
        raw.put(section, new LinkedHashMap<>());
        for (String rawLine : iniContent.split("\\R")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue;
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.substring(1, line.length() - 1).trim();
                raw.computeIfAbsent(section, k -> new LinkedHashMap<>());
                continue;
            }
            int eq = line.indexOf('=');
            if (eq > 0) {
                raw.get(section).put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
        }
        Map<String, Map<String, String>> resolved = new LinkedHashMap<>();
        for (var secEntry : raw.entrySet()) {
            Map<String, String> outSec = new LinkedHashMap<>();
            for (var kv : secEntry.getValue().entrySet()) {
                outSec.put(kv.getKey(), resolveValue(raw, secEntry.getKey(), kv.getKey(), new HashSet<>()));
            }
            resolved.put(secEntry.getKey(), outSec);
        }
        return resolved;
    }

    private static String resolveValue(Map<String, Map<String, String>> raw, String section, String key, Set<String> visiting) {
        String id = section + "." + key;
        if (!visiting.add(id)) {
            throw new IllegalArgumentException("Circular INI interpolation detected at " + id);
        }
        try {
            Map<String, String> sec = raw.get(section);
            String val = sec == null ? null : sec.get(key);
            if (val == null) return "";
            Matcher m = PLACEHOLDER.matcher(val);
            StringBuilder sb = new StringBuilder();
            while (m.find()) {
                String ref = m.group(1).trim();
                String refSec = section;
                String refKey = ref;
                int dot = ref.indexOf('.');
                if (dot > 0) {
                    refSec = ref.substring(0, dot);
                    refKey = ref.substring(dot + 1);
                }
                String repl = resolveValue(raw, refSec, refKey, visiting);
                m.appendReplacement(sb, Matcher.quoteReplacement(repl));
            }
            m.appendTail(sb);
            return sb.toString();
        } finally {
            visiting.remove(id);
        }
    }
}
