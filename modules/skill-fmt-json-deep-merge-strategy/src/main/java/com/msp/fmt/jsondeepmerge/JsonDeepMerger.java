package com.msp.fmt.jsondeepmerge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 strategy-based JSON deep merger over nested {@code Map<String, Object>} /
 * {@code List<Object>} trees and raw JSON strings.
 *
 * <p>All operations are immutable with respect to input maps and lists, and preserve
 * deterministic insertion order via {@link LinkedHashMap}.
 */
public final class JsonDeepMerger {

    private JsonDeepMerger() {
    }

    public static Map<String, Object> merge(Map<String, Object> base, Map<String, Object> override) {
        return merge(base, override, DeepMergeOptions.defaults());
    }

    public static Map<String, Object> merge(
            Map<String, Object> base,
            Map<String, Object> override,
            DeepMergeOptions options) {
        Objects.requireNonNull(base, "base must not be null");
        Objects.requireNonNull(override, "override must not be null");
        Objects.requireNonNull(options, "options must not be null");
        return mergeMaps(base, override, options);
    }

    /**
     * Folds multiple configuration layers left-to-right using the specified merge options.
     */
    public static Map<String, Object> mergeAll(List<Map<String, Object>> layers, DeepMergeOptions options) {
        Objects.requireNonNull(layers, "layers must not be null");
        Objects.requireNonNull(options, "options must not be null");
        Map<String, Object> acc = new LinkedHashMap<>();
        for (Map<String, Object> layer : layers) {
            if (layer == null) {
                throw new IllegalArgumentException("layer element must not be null");
            }
            acc = mergeMaps(acc, layer, options);
        }
        return acc;
    }

    /**
     * Parses two JSON object strings, deep-merges them according to {@code options}, and returns
     * the merged {@link LinkedHashMap}.
     */
    public static Map<String, Object> mergeJsonToMap(
            String baseJson,
            String overrideJson,
            DeepMergeOptions options) {
        Objects.requireNonNull(baseJson, "baseJson must not be null");
        Objects.requireNonNull(overrideJson, "overrideJson must not be null");
        Objects.requireNonNull(options, "options must not be null");

        Object baseObj = SimpleJsonCodec.parse(baseJson);
        Object overrideObj = SimpleJsonCodec.parse(overrideJson);
        if (!(baseObj instanceof Map<?, ?>) || !(overrideObj instanceof Map<?, ?>)) {
            throw new JsonDeepMergeException("Both baseJson and overrideJson must be JSON objects");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> baseMap = (Map<String, Object>) baseObj;
        @SuppressWarnings("unchecked")
        Map<String, Object> overrideMap = (Map<String, Object>) overrideObj;
        return mergeMaps(baseMap, overrideMap, options);
    }

    /**
     * Parses two JSON object strings, deep-merges them according to {@code options}, and returns
     * the deterministic compact JSON string.
     */
    public static String mergeJson(
            String baseJson,
            String overrideJson,
            DeepMergeOptions options) {
        Map<String, Object> merged = mergeJsonToMap(baseJson, overrideJson, options);
        return SimpleJsonCodec.stringify(merged);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mergeMaps(
            Map<String, Object> base,
            Map<String, Object> override,
            DeepMergeOptions options) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : base.entrySet()) {
            result.put(entry.getKey(), deepCopy(entry.getValue()));
        }

        for (Map.Entry<String, Object> entry : override.entrySet()) {
            String key = entry.getKey();
            Object overrideVal = entry.getValue();

            if (overrideVal == null) {
                switch (options.nullHandling()) {
                    case OVERWRITE -> result.put(key, null);
                    case IGNORE_NULL -> {
                        // Keep base value if present; do not add key if absent
                    }
                    case DELETE_KEY -> result.remove(key);
                }
                continue;
            }

            if (result.containsKey(key)) {
                Object baseVal = result.get(key);
                if (baseVal instanceof Map<?, ?> baseChild && overrideVal instanceof Map<?, ?> overrideChild) {
                    result.put(key, mergeMaps(
                            (Map<String, Object>) baseChild,
                            (Map<String, Object>) overrideChild,
                            options));
                    continue;
                }
                if (baseVal instanceof List<?> baseList && overrideVal instanceof List<?> overrideList) {
                    result.put(key, mergeLists(baseList, overrideList, options));
                    continue;
                }
            }

            result.put(key, deepCopy(overrideVal));
        }

        return result;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> mergeLists(
            List<?> baseList,
            List<?> overrideList,
            DeepMergeOptions options) {
        return switch (options.arrayStrategy()) {
            case REPLACE -> {
                List<Object> out = new ArrayList<>(overrideList.size());
                for (Object item : overrideList) {
                    out.add(deepCopy(item));
                }
                yield out;
            }
            case CONCAT -> {
                List<Object> out = new ArrayList<>(baseList.size() + overrideList.size());
                for (Object item : baseList) {
                    out.add(deepCopy(item));
                }
                for (Object item : overrideList) {
                    out.add(deepCopy(item));
                }
                yield out;
            }
            case UNION_DISTINCT -> {
                List<Object> out = new ArrayList<>(baseList.size() + overrideList.size());
                for (Object item : baseList) {
                    Object copy = deepCopy(item);
                    if (!containsEqual(out, copy)) {
                        out.add(copy);
                    }
                }
                for (Object item : overrideList) {
                    Object copy = deepCopy(item);
                    if (!containsEqual(out, copy)) {
                        out.add(copy);
                    }
                }
                yield out;
            }
            case MERGE_BY_INDEX -> {
                int maxLen = Math.max(baseList.size(), overrideList.size());
                List<Object> out = new ArrayList<>(maxLen);
                for (int i = 0; i < maxLen; i++) {
                    boolean hasBase = i < baseList.size();
                    boolean hasOverride = i < overrideList.size();
                    if (hasBase && hasOverride) {
                        Object b = baseList.get(i);
                        Object o = overrideList.get(i);
                        if (o == null && options.nullHandling() == NullHandling.IGNORE_NULL) {
                            out.add(deepCopy(b));
                        } else if (b instanceof Map<?, ?> bMap && o instanceof Map<?, ?> oMap) {
                            out.add(mergeMaps(
                                    (Map<String, Object>) bMap,
                                    (Map<String, Object>) oMap,
                                    options));
                        } else if (b instanceof List<?> bSub && o instanceof List<?> oSub) {
                            out.add(mergeLists(bSub, oSub, options));
                        } else {
                            out.add(deepCopy(o));
                        }
                    } else if (hasBase) {
                        out.add(deepCopy(baseList.get(i)));
                    } else {
                        out.add(deepCopy(overrideList.get(i)));
                    }
                }
                yield out;
            }
        };
    }

    private static boolean containsEqual(List<Object> list, Object candidate) {
        for (Object existing : list) {
            if (Objects.equals(existing, candidate)) {
                return true;
            }
        }
        return false;
    }

    private static Object deepCopy(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new LinkedHashMap<>(map.size());
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                copy.put(String.valueOf(entry.getKey()), deepCopy(entry.getValue()));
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

    /**
     * Minimal self-contained RFC 8259 JSON parser and serializer (zero external dependencies).
     */
    static final class SimpleJsonCodec {
        private final String input;
        private int pos;

        private SimpleJsonCodec(String input) {
            this.input = input;
        }

        static Object parse(String json) {
            SimpleJsonCodec parser = new SimpleJsonCodec(json);
            parser.skipWs();
            Object value = parser.parseValue(0);
            parser.skipWs();
            if (parser.pos != parser.input.length()) {
                throw new JsonDeepMergeException("Unexpected trailing character at index " + parser.pos);
            }
            return value;
        }

        static String stringify(Object value) {
            StringBuilder sb = new StringBuilder();
            writeValue(value, sb);
            return sb.toString();
        }

        private Object parseValue(int depth) {
            if (depth > 512) {
                throw new JsonDeepMergeException("Maximum nesting depth exceeded");
            }
            skipWs();
            if (pos >= input.length()) {
                throw new JsonDeepMergeException("Unexpected end of JSON input");
            }
            char c = input.charAt(pos);
            return switch (c) {
                case '{' -> parseObject(depth + 1);
                case '[' -> parseArray(depth + 1);
                case '"' -> parseString();
                case 't' -> parseLiteral("true", Boolean.TRUE);
                case 'f' -> parseLiteral("false", Boolean.FALSE);
                case 'n' -> parseLiteral("null", null);
                default -> {
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        yield parseNumber();
                    }
                    throw new JsonDeepMergeException("Unexpected character '" + c + "' at index " + pos);
                }
            };
        }

        private Map<String, Object> parseObject(int depth) {
            pos++; // '{'
            Map<String, Object> map = new LinkedHashMap<>();
            skipWs();
            if (peek('}')) {
                pos++;
                return map;
            }
            while (true) {
                skipWs();
                if (!peek('"')) {
                    throw new JsonDeepMergeException("Expected string key at index " + pos);
                }
                String key = parseString();
                skipWs();
                expect(':');
                Object val = parseValue(depth);
                map.put(key, val);
                skipWs();
                if (peek(',')) {
                    pos++;
                } else if (peek('}')) {
                    pos++;
                    return map;
                } else {
                    throw new JsonDeepMergeException("Expected ',' or '}' at index " + pos);
                }
            }
        }

        private List<Object> parseArray(int depth) {
            pos++; // '['
            List<Object> list = new ArrayList<>();
            skipWs();
            if (peek(']')) {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue(depth));
                skipWs();
                if (peek(',')) {
                    pos++;
                } else if (peek(']')) {
                    pos++;
                    return list;
                } else {
                    throw new JsonDeepMergeException("Expected ',' or ']' at index " + pos);
                }
            }
        }

        private String parseString() {
            pos++; // '"'
            StringBuilder sb = new StringBuilder();
            while (pos < input.length()) {
                char c = input.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= input.length()) {
                        throw new JsonDeepMergeException("Unterminated escape sequence");
                    }
                    char esc = input.charAt(pos++);
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > input.length()) {
                                throw new JsonDeepMergeException("Invalid unicode escape");
                            }
                            String hex = input.substring(pos, pos + 4);
                            pos += 4;
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException e) {
                                throw new JsonDeepMergeException("Invalid unicode escape: \\u" + hex, e);
                            }
                        }
                        default -> throw new JsonDeepMergeException("Invalid escape character: \\" + esc);
                    }
                } else if (c < 0x20) {
                    throw new JsonDeepMergeException("Unescaped control character in string at index " + (pos - 1));
                } else {
                    sb.append(c);
                }
            }
            throw new JsonDeepMergeException("Unterminated string literal");
        }

        private Object parseNumber() {
            int start = pos;
            if (peek('-')) {
                pos++;
            }
            if (pos >= input.length()) {
                throw new JsonDeepMergeException("Invalid number at index " + start);
            }
            if (input.charAt(pos) == '0') {
                pos++;
            } else if (input.charAt(pos) >= '1' && input.charAt(pos) <= '9') {
                while (pos < input.length() && Character.isDigit(input.charAt(pos))) {
                    pos++;
                }
            } else {
                throw new JsonDeepMergeException("Invalid number at index " + start);
            }
            boolean isFloat = false;
            if (peek('.')) {
                isFloat = true;
                pos++;
                if (pos >= input.length() || !Character.isDigit(input.charAt(pos))) {
                    throw new JsonDeepMergeException("Invalid fraction in number at index " + start);
                }
                while (pos < input.length() && Character.isDigit(input.charAt(pos))) {
                    pos++;
                }
            }
            if (peek('e') || peek('E')) {
                isFloat = true;
                pos++;
                if (peek('+') || peek('-')) {
                    pos++;
                }
                if (pos >= input.length() || !Character.isDigit(input.charAt(pos))) {
                    throw new JsonDeepMergeException("Invalid exponent in number at index " + start);
                }
                while (pos < input.length() && Character.isDigit(input.charAt(pos))) {
                    pos++;
                }
            }
            String numStr = input.substring(start, pos);
            try {
                if (isFloat) {
                    return Double.parseDouble(numStr);
                }
                return Long.parseLong(numStr);
            } catch (NumberFormatException e) {
                return Double.parseDouble(numStr);
            }
        }

        private Object parseLiteral(String literal, Object value) {
            if (!input.startsWith(literal, pos)) {
                throw new JsonDeepMergeException("Unexpected token at index " + pos);
            }
            pos += literal.length();
            return value;
        }

        private void skipWs() {
            while (pos < input.length()) {
                char c = input.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private boolean peek(char expected) {
            return pos < input.length() && input.charAt(pos) == expected;
        }

        private void expect(char expected) {
            if (!peek(expected)) {
                throw new JsonDeepMergeException("Expected '" + expected + "' at index " + pos);
            }
            pos++;
        }

        private static void writeValue(Object value, StringBuilder sb) {
            if (value == null) {
                sb.append("null");
            } else if (value instanceof String s) {
                writeString(s, sb);
            } else if (value instanceof Boolean b) {
                sb.append(b ? "true" : "false");
            } else if (value instanceof Number n) {
                if (n instanceof Double d && (d.isNaN() || d.isInfinite())) {
                    throw new JsonDeepMergeException("Non-finite number cannot be serialized to JSON: " + d);
                }
                sb.append(n);
            } else if (value instanceof Map<?, ?> map) {
                sb.append('{');
                boolean first = true;
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    if (!first) {
                        sb.append(',');
                    }
                    first = false;
                    writeString(String.valueOf(entry.getKey()), sb);
                    sb.append(':');
                    writeValue(entry.getValue(), sb);
                }
                sb.append('}');
            } else if (value instanceof List<?> list) {
                sb.append('[');
                for (int i = 0; i < list.size(); i++) {
                    if (i > 0) {
                        sb.append(',');
                    }
                    writeValue(list.get(i), sb);
                }
                sb.append(']');
            } else {
                writeString(value.toString(), sb);
            }
        }

        private static void writeString(String s, StringBuilder sb) {
            sb.append('"');
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '"' -> sb.append("\\\"");
                    case '\\' -> sb.append("\\\\");
                    case '\b' -> sb.append("\\b");
                    case '\f' -> sb.append("\\f");
                    case '\n' -> sb.append("\\n");
                    case '\r' -> sb.append("\\r");
                    case '\t' -> sb.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            sb.append(String.format("\\u%04x", (int) c));
                        } else {
                            sb.append(c);
                        }
                    }
                }
            }
            sb.append('"');
        }
    }
}
