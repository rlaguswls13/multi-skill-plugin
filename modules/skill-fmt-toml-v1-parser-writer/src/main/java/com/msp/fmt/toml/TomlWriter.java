package com.msp.fmt.toml;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 TOML v1.0.0 writer that serializes nested {@code Map<String, Object>} structures
 * into valid TOML with {@code [section]} headers, properly quoted keys, escaped strings, numbers,
 * booleans, and inline arrays.
 */
public final class TomlWriter {

    private TomlWriter() {
    }

    public static String write(Map<String, Object> document) {
        Objects.requireNonNull(document, "document must not be null");
        StringBuilder sb = new StringBuilder();
        writeTable(sb, List.of(), document);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void writeTable(StringBuilder sb, List<String> path, Map<String, Object> table) {
        List<Map.Entry<String, Object>> scalars = new ArrayList<>();
        List<Map.Entry<String, Map<String, Object>>> subTables = new ArrayList<>();

        for (Map.Entry<String, Object> entry : table.entrySet()) {
            String key = Objects.requireNonNull(entry.getKey(), "TOML key must not be null");
            Object value = entry.getValue();
            if (value == null) {
                throw new IllegalArgumentException("TOML does not support null values (key: " + key + ")");
            }
            if (value instanceof Map<?, ?> sub) {
                subTables.add(Map.entry(key, (Map<String, Object>) sub));
            } else {
                scalars.add(entry);
            }
        }

        if (!path.isEmpty() && (!scalars.isEmpty() || subTables.isEmpty())) {
            if (!sb.isEmpty()) {
                sb.append('\n');
            }
            sb.append('[').append(formatKeyPath(path)).append("]\n");
        }

        for (Map.Entry<String, Object> entry : scalars) {
            sb.append(formatKey(entry.getKey()))
                    .append(" = ")
                    .append(formatValue(entry.getValue()))
                    .append('\n');
        }

        for (Map.Entry<String, Map<String, Object>> sub : subTables) {
            List<String> childPath = new ArrayList<>(path);
            childPath.add(sub.getKey());
            writeTable(sb, childPath, sub.getValue());
        }
    }

    private static String formatKeyPath(List<String> path) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            if (i > 0) {
                sb.append('.');
            }
            sb.append(formatKey(path.get(i)));
        }
        return sb.toString();
    }

    private static String formatKey(String key) {
        if (!key.isEmpty() && isBareKey(key)) {
            return key;
        }
        return formatString(key);
    }

    private static boolean isBareKey(String key) {
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z')
                    || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9')
                    || c == '_'
                    || c == '-';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    private static String formatValue(Object value) {
        if (value instanceof String s) {
            return formatString(s);
        }
        if (value instanceof Boolean b) {
            return b ? "true" : "false";
        }
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return Long.toString(((Number) value).longValue());
        }
        if (value instanceof Double || value instanceof Float) {
            double d = ((Number) value).doubleValue();
            if (Double.isNaN(d)) {
                return "nan";
            }
            if (d == Double.POSITIVE_INFINITY) {
                return "inf";
            }
            if (d == Double.NEGATIVE_INFINITY) {
                return "-inf";
            }
            String s = Double.toString(d);
            return (s.indexOf('.') >= 0 || s.indexOf('E') >= 0 || s.indexOf('e') >= 0) ? s : s + ".0";
        }
        if (value instanceof List<?> list) {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(formatValue(list.get(i)));
            }
            sb.append(']');
            return sb.toString();
        }
        if (value instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{ ");
            boolean first = true;
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (!first) {
                    sb.append(", ");
                }
                first = false;
                sb.append(formatKey(String.valueOf(e.getKey())))
                        .append(" = ")
                        .append(formatValue(e.getValue()));
            }
            sb.append(" }");
            return sb.toString();
        }
        throw new IllegalArgumentException("Unsupported TOML value type: " + value.getClass().getName());
    }

    private static String formatString(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\t' -> sb.append("\\t");
                case '\n' -> sb.append("\\n");
                case '\f' -> sb.append("\\f");
                case '\r' -> sb.append("\\r");
                default -> {
                    if (c < 0x20 || c == 0x7F) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
