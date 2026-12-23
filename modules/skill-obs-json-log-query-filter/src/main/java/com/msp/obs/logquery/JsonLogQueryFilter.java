package com.msp.obs.logquery;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 NDJSON structured log parser and field/substring query filter.
 */
public final class JsonLogQueryFilter {

    private static final Pattern PAIR = Pattern.compile(
            "\"((?:\\\\.|[^\"\\\\])*)\"\\s*:\\s*(?:\"((?:\\\\.|[^\"\\\\])*)\"|(-?\\d+(?:\\.\\d+)?)|true|false|null)");

    private JsonLogQueryFilter() {
    }

    public static Map<String, String> parseFlatJsonObject(String line) {
        Objects.requireNonNull(line, "line must not be null");
        Map<String, String> map = new LinkedHashMap<>();
        Matcher m = PAIR.matcher(line);
        while (m.find()) {
            String key = unescape(m.group(1));
            String raw = m.group(0);
            String val;
            if (m.group(2) != null) {
                val = unescape(m.group(2));
            } else if (m.group(3) != null) {
                val = m.group(3);
            } else {
                int colon = raw.indexOf(':');
                val = raw.substring(colon + 1).trim();
            }
            map.put(key, val);
        }
        return map;
    }

    public static List<Map<String, String>> parseNdjson(String ndjson) {
        Objects.requireNonNull(ndjson, "ndjson must not be null");
        List<Map<String, String>> out = new ArrayList<>();
        for (String raw : ndjson.split("\\R")) {
            String line = raw.trim();
            if (!line.isEmpty() && line.startsWith("{")) {
                out.add(parseFlatJsonObject(line));
            }
        }
        return List.copyOf(out);
    }

    public static List<Map<String, String>> filter(List<Map<String, String>> logs,
                                                   String equalsField, String equalsValue,
                                                   String messageContains) {
        Objects.requireNonNull(logs, "logs must not be null");
        List<Map<String, String>> out = new ArrayList<>();
        for (Map<String, String> entry : logs) {
            if (equalsField != null && !Objects.equals(entry.get(equalsField), equalsValue)) {
                continue;
            }
            if (messageContains != null && !messageContains.isEmpty()) {
                String msg = entry.getOrDefault("message", entry.getOrDefault("msg", ""));
                if (!msg.contains(messageContains)) {
                    continue;
                }
            }
            out.add(entry);
        }
        return List.copyOf(out);
    }

    private static String unescape(String s) {
        return s.replace("\\\"", "\"").replace("\\\\", "\\").replace("\\n", "\n").replace("\\t", "\t");
    }
}
