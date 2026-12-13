package com.msp.fmt.yamljson;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 lightweight bidirectional YAML &lt;-&gt; JSON converter preserving primitives,
 * numbers, booleans, nulls, nested maps/lists in deterministic {@link LinkedHashMap} order,
 * and optional comment extraction / re-attachment metadata.
 */
public final class YamlJsonConverter {

    private YamlJsonConverter() {
    }

    public static String yamlToJson(String yaml) {
        return yamlToJson(yaml, true);
    }

    public static String yamlToJson(String yaml, boolean pretty) {
        Objects.requireNonNull(yaml, "yaml must not be null");
        Object value = parseYaml(yaml);
        return toJson(value, pretty);
    }

    public static String jsonToYaml(String json) {
        return jsonToYaml(json, 2);
    }

    public static String jsonToYaml(String json, int indentSpaces) {
        Objects.requireNonNull(json, "json must not be null");
        Object value = parseJson(json);
        return toYaml(value, indentSpaces);
    }

    public static Object parseYaml(String yaml) {
        Objects.requireNonNull(yaml, "yaml must not be null");
        return parseYamlWithComments(yaml).value();
    }

    public static YamlDocumentWithComments parseYamlWithComments(String yaml) {
        Objects.requireNonNull(yaml, "yaml must not be null");
        String normalized = yaml.replace("\r\n", "\n").replace('\r', '\n');
        return new YamlParser(normalized).parse();
    }

    public static Object parseJson(String json) {
        Objects.requireNonNull(json, "json must not be null");
        return new JsonParser(json).parse();
    }

    public static String toJson(Object value, boolean pretty) {
        StringBuilder sb = new StringBuilder();
        writeJsonValue(value, sb, pretty, 0);
        return sb.toString();
    }

    public static String toYaml(Object value, int indentSpaces) {
        return toYamlWithComments(value, List.of(), indentSpaces);
    }

    public static String toYamlWithComments(Object value, List<YamlComment> comments) {
        return toYamlWithComments(value, comments, 2);
    }

    public static String toYamlWithComments(Object value, List<YamlComment> comments, int indentSpaces) {
        Objects.requireNonNull(comments, "comments must not be null");
        if (indentSpaces < 1 || indentSpaces > 8) {
            throw new IllegalArgumentException("indentSpaces must be between 1 and 8");
        }
        Map<String, List<YamlComment>> preComments = new LinkedHashMap<>();
        Map<String, String> inlineComments = new LinkedHashMap<>();
        for (YamlComment c : comments) {
            if (c.inline()) {
                inlineComments.put(c.jsonPointer(), c.text());
            } else {
                preComments.computeIfAbsent(c.jsonPointer(), k -> new ArrayList<>()).add(c);
            }
        }

        StringBuilder sb = new StringBuilder();
        List<YamlComment> headers = preComments.get("");
        if (headers != null && !headers.isEmpty()) {
            for (YamlComment h : headers) {
                sb.append("# ").append(h.text()).append('\n');
            }
            sb.append('\n');
        }
        writeYamlNode(value, sb, 0, indentSpaces, "", preComments, inlineComments);
        if (!sb.isEmpty() && sb.charAt(sb.length() - 1) != '\n') {
            sb.append('\n');
        }
        return sb.toString();
    }

    // ==================== YAML Writer ====================

    private static void writeYamlNode(
            Object value,
            StringBuilder sb,
            int indent,
            int indentStep,
            String pointer,
            Map<String, List<YamlComment>> preComments,
            Map<String, String> inlineComments) {
        if (value instanceof Map<?, ?> map) {
            if (map.isEmpty()) {
                sb.append("{}\n");
                return;
            }
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                Object val = entry.getValue();
                String childPtr = pointer + "/" + escapePointerToken(key);

                List<YamlComment> pre = preComments.get(childPtr);
                if (pre != null) {
                    for (YamlComment c : pre) {
                        appendIndent(sb, indent);
                        sb.append("# ").append(c.text()).append('\n');
                    }
                }

                appendIndent(sb, indent);
                sb.append(formatYamlKey(key)).append(':');
                String inline = inlineComments.get(childPtr);

                if (val instanceof Map<?, ?> childMap) {
                    if (childMap.isEmpty()) {
                        sb.append(" {}");
                        if (inline != null) {
                            sb.append(" # ").append(inline);
                        }
                        sb.append('\n');
                    } else {
                        if (inline != null) {
                            sb.append(" # ").append(inline);
                        }
                        sb.append('\n');
                        writeYamlNode(childMap, sb, indent + indentStep, indentStep, childPtr, preComments, inlineComments);
                    }
                } else if (val instanceof List<?> childList) {
                    if (childList.isEmpty()) {
                        sb.append(" []");
                        if (inline != null) {
                            sb.append(" # ").append(inline);
                        }
                        sb.append('\n');
                    } else {
                        if (inline != null) {
                            sb.append(" # ").append(inline);
                        }
                        sb.append('\n');
                        writeYamlNode(childList, sb, indent + indentStep, indentStep, childPtr, preComments, inlineComments);
                    }
                } else {
                    sb.append(' ').append(formatYamlScalar(val));
                    if (inline != null) {
                        sb.append(" # ").append(inline);
                    }
                    sb.append('\n');
                }
            }
        } else if (value instanceof List<?> list) {
            if (list.isEmpty()) {
                sb.append("[]\n");
                return;
            }
            for (int i = 0; i < list.size(); i++) {
                Object item = list.get(i);
                String itemPtr = pointer + "/" + i;
                appendIndent(sb, indent);
                if (item instanceof Map<?, ?> m && !m.isEmpty()) {
                    sb.append("-\n");
                    writeYamlNode(m, sb, indent + indentStep, indentStep, itemPtr, preComments, inlineComments);
                } else if (item instanceof List<?> l && !l.isEmpty()) {
                    sb.append("-\n");
                    writeYamlNode(l, sb, indent + indentStep, indentStep, itemPtr, preComments, inlineComments);
                } else if (item instanceof Map<?, ?>) {
                    sb.append("- {}\n");
                } else if (item instanceof List<?>) {
                    sb.append("- []\n");
                } else {
                    sb.append("- ").append(formatYamlScalar(item)).append('\n');
                }
            }
        } else {
            sb.append(formatYamlScalar(value)).append('\n');
        }
    }

    private static String formatYamlKey(String key) {
        if (needsYamlQuoting(key) || key.contains(":")) {
            return quoteDouble(key);
        }
        return key;
    }

    private static String formatYamlScalar(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Boolean b) {
            return b ? "true" : "false";
        }
        if (value instanceof Number n) {
            return n.toString();
        }
        String s = value.toString();
        if (needsYamlQuoting(s)) {
            return quoteDouble(s);
        }
        return s;
    }

    private static boolean needsYamlQuoting(String s) {
        if (s.isEmpty()) {
            return true;
        }
        if (Character.isWhitespace(s.charAt(0)) || Character.isWhitespace(s.charAt(s.length() - 1))) {
            return true;
        }
        String lower = s.toLowerCase();
        if (lower.equals("true") || lower.equals("false") || lower.equals("null") || s.equals("~")) {
            return true;
        }
        if (s.matches("[-+]?[0-9]+")
                || s.matches("[-+]?([0-9]+\\.[0-9]*|\\.[0-9]+)([eE][-+]?[0-9]+)?")
                || s.matches("[-+]?[0-9]+[eE][-+]?[0-9]+")) {
            return true;
        }
        char first = s.charAt(0);
        if (first == '-' || first == '?' || first == '#' || first == '&' || first == '*'
                || first == '!' || first == '|' || first == '>' || first == '%' || first == '@'
                || first == '`' || first == '{' || first == '}' || first == '[' || first == ']'
                || first == ',' || first == '"' || first == '\'') {
            return true;
        }
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\n' || c == '\r' || c == '\t' || c == '"' || c == '{' || c == '}'
                    || c == '[' || c == ']' || c == '#' || c < 0x20) {
                return true;
            }
            if (c == ':' && (i + 1 == s.length() || s.charAt(i + 1) == ' ')) {
                return true;
            }
        }
        return false;
    }

    private static String quoteDouble(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 2);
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
        return sb.toString();
    }

    private static void appendIndent(StringBuilder sb, int spaces) {
        for (int i = 0; i < spaces; i++) {
            sb.append(' ');
        }
    }

    // ==================== JSON Writer ====================

    private static void writeJsonValue(Object value, StringBuilder sb, boolean pretty, int depth) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof Boolean b) {
            sb.append(b ? "true" : "false");
        } else if (value instanceof Number n) {
            if (n instanceof Double d && (d.isNaN() || d.isInfinite())) {
                throw new YamlJsonException("Non-finite number cannot be serialized to JSON: " + d);
            }
            sb.append(n);
        } else if (value instanceof String s) {
            sb.append(quoteDouble(s));
        } else if (value instanceof Map<?, ?> map) {
            if (map.isEmpty()) {
                sb.append("{}");
                return;
            }
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                if (pretty) {
                    sb.append('\n');
                    appendIndent(sb, (depth + 1) * 2);
                }
                sb.append(quoteDouble(String.valueOf(entry.getKey())));
                sb.append(pretty ? ": " : ":");
                writeJsonValue(entry.getValue(), sb, pretty, depth + 1);
            }
            if (pretty) {
                sb.append('\n');
                appendIndent(sb, depth * 2);
            }
            sb.append('}');
        } else if (value instanceof List<?> list) {
            if (list.isEmpty()) {
                sb.append("[]");
                return;
            }
            sb.append('[');
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                if (pretty) {
                    sb.append('\n');
                    appendIndent(sb, (depth + 1) * 2);
                }
                writeJsonValue(list.get(i), sb, pretty, depth + 1);
            }
            if (pretty) {
                sb.append('\n');
                appendIndent(sb, depth * 2);
            }
            sb.append(']');
        } else {
            sb.append(quoteDouble(value.toString()));
        }
    }

    private static String escapePointerToken(String token) {
        return token.replace("~", "~0").replace("/", "~1");
    }

    // ==================== YAML Parser (with Comment Tracking) ====================

    private static final class YamlParser {
        private final String[] lines;
        private int idx = 0;
        private final List<YamlComment> comments = new ArrayList<>();
        private final List<String> pendingComments = new ArrayList<>();
        private final Deque<String> pointerTokens = new ArrayDeque<>();
        private boolean seenContent = false;

        YamlParser(String content) {
            this.lines = content.isEmpty() ? new String[0] : content.split("\n", -1);
        }

        YamlDocumentWithComments parse() {
            consumeCommentsAndBlanks();
            if (idx >= lines.length) {
                flushPendingTo("");
                return new YamlDocumentWithComments(null, comments);
            }
            int baseIndent = countLeadingSpaces(lines[idx]);
            String code = splitCodeAndComment(lines[idx])[0].trim();
            Object value;
            if (code.startsWith("- ") || code.equals("-")) {
                flushPendingTo("");
                value = parseBlockSequence(baseIndent);
            } else if (findMappingColon(code) >= 0) {
                value = parseBlockMapping(baseIndent);
            } else {
                flushPendingTo("");
                idx++;
                value = parseInlineValue(code);
            }
            return new YamlDocumentWithComments(value, comments);
        }

        private Map<String, Object> parseBlockMapping(int indent) {
            Map<String, Object> map = new LinkedHashMap<>();
            while (true) {
                consumeCommentsAndBlanks();
                if (idx >= lines.length) {
                    break;
                }
                int lineIndent = countLeadingSpaces(lines[idx]);
                if (lineIndent < indent) {
                    break;
                }
                if (lineIndent > indent) {
                    throw new YamlJsonException("Unexpected YAML indentation at line " + (idx + 1));
                }
                String[] parts = splitCodeAndComment(lines[idx]);
                String code = parts[0].trim();
                String inlineComment = parts[1];
                if (code.startsWith("- ") || code.equals("-")) {
                    break;
                }
                int colon = findMappingColon(code);
                if (colon < 0) {
                    throw new YamlJsonException("Expected YAML mapping entry at line " + (idx + 1));
                }
                seenContent = true;
                String key = unquoteKey(code.substring(0, colon).trim());
                String rest = code.substring(colon + 1).trim();
                idx++;

                pointerTokens.addLast(escapePointerToken(key));
                String ptr = buildPointer();
                flushPendingTo(ptr);
                if (inlineComment != null) {
                    comments.add(new YamlComment(ptr, inlineComment, true));
                }

                Object value;
                if (rest.isEmpty()) {
                    value = parseNestedValue(indent);
                } else if (isBlockScalarHeader(rest)) {
                    value = parseBlockScalar(rest, indent);
                } else {
                    value = parseInlineValue(rest);
                }
                map.put(key, value);
                pointerTokens.removeLast();
            }
            return map;
        }

        private List<Object> parseBlockSequence(int indent) {
            List<Object> list = new ArrayList<>();
            int itemIndex = 0;
            while (true) {
                consumeCommentsAndBlanks();
                if (idx >= lines.length) {
                    break;
                }
                int lineIndent = countLeadingSpaces(lines[idx]);
                if (lineIndent < indent) {
                    break;
                }
                if (lineIndent > indent) {
                    throw new YamlJsonException("Unexpected YAML sequence indentation at line " + (idx + 1));
                }
                String[] parts = splitCodeAndComment(lines[idx]);
                String code = parts[0].trim();
                if (!code.startsWith("- ") && !code.equals("-")) {
                    break;
                }
                seenContent = true;
                String rest = code.length() > 1 ? code.substring(1).trim() : "";
                idx++;

                pointerTokens.addLast(Integer.toString(itemIndex));
                Object item;
                if (rest.isEmpty()) {
                    item = parseNestedValue(indent);
                } else if (isBlockScalarHeader(rest)) {
                    item = parseBlockScalar(rest, indent);
                } else if (findMappingColon(rest) >= 0 && !rest.startsWith("{") && !rest.startsWith("[")) {
                    int itemIndent = indent + 2;
                    Map<String, Object> itemMap = new LinkedHashMap<>();
                    int colon = findMappingColon(rest);
                    String firstKey = unquoteKey(rest.substring(0, colon).trim());
                    String firstRest = rest.substring(colon + 1).trim();
                    Object firstVal = firstRest.isEmpty() ? parseNestedValue(itemIndent) : parseInlineValue(firstRest);
                    itemMap.put(firstKey, firstVal);
                    consumeCommentsAndBlanks();
                    if (idx < lines.length && countLeadingSpaces(lines[idx]) >= itemIndent) {
                        Map<String, Object> more = parseBlockMapping(countLeadingSpaces(lines[idx]));
                        itemMap.putAll(more);
                    }
                    item = itemMap;
                } else {
                    item = parseInlineValue(rest);
                }
                list.add(item);
                pointerTokens.removeLast();
                itemIndex++;
            }
            return list;
        }

        private Object parseNestedValue(int parentIndent) {
            consumeCommentsAndBlanks();
            if (idx >= lines.length) {
                return null;
            }
            int nextIndent = countLeadingSpaces(lines[idx]);
            String nextCode = splitCodeAndComment(lines[idx])[0].trim();
            if (nextIndent == parentIndent && (nextCode.startsWith("- ") || nextCode.equals("-"))) {
                return parseBlockSequence(nextIndent);
            }
            if (nextIndent <= parentIndent) {
                return null;
            }
            if (nextCode.startsWith("- ") || nextCode.equals("-")) {
                return parseBlockSequence(nextIndent);
            }
            if (findMappingColon(nextCode) >= 0) {
                return parseBlockMapping(nextIndent);
            }
            idx++;
            return parseInlineValue(nextCode);
        }

        private String parseBlockScalar(String header, int parentIndent) {
            boolean folded = header.charAt(0) == '>';
            char chomp = header.length() > 1 ? header.charAt(1) : ' ';
            List<String> blockLines = new ArrayList<>();
            int blockIndent = -1;
            while (idx < lines.length) {
                String line = lines[idx];
                if (line.trim().isEmpty()) {
                    blockLines.add("");
                    idx++;
                    continue;
                }
                int lineIndent = countLeadingSpaces(line);
                if (lineIndent <= parentIndent) {
                    break;
                }
                if (blockIndent < 0) {
                    blockIndent = lineIndent;
                }
                blockLines.add(line.length() >= blockIndent ? line.substring(blockIndent) : "");
                idx++;
            }
            int end = blockLines.size();
            if (chomp != '+') {
                while (end > 0 && blockLines.get(end - 1).isEmpty()) {
                    end--;
                }
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < end; i++) {
                if (i > 0) {
                    sb.append(folded && !blockLines.get(i).isEmpty() && !blockLines.get(i - 1).isEmpty() ? ' ' : '\n');
                }
                sb.append(blockLines.get(i));
            }
            if (chomp != '-' && end > 0) {
                sb.append('\n');
            }
            return sb.toString();
        }

        private void consumeCommentsAndBlanks() {
            while (idx < lines.length) {
                String trimmed = lines[idx].trim();
                if (trimmed.isEmpty()) {
                    if (!seenContent && !pendingComments.isEmpty()) {
                        flushPendingTo("");
                    }
                    idx++;
                } else if (trimmed.startsWith("#")) {
                    pendingComments.add(trimmed.substring(1).trim());
                    idx++;
                } else if (trimmed.equals("---") || trimmed.equals("...")) {
                    idx++;
                } else {
                    break;
                }
            }
        }

        private void flushPendingTo(String pointer) {
            for (String text : pendingComments) {
                comments.add(new YamlComment(pointer, text, false));
            }
            pendingComments.clear();
        }

        private String buildPointer() {
            StringBuilder sb = new StringBuilder();
            for (String token : pointerTokens) {
                sb.append('/').append(token);
            }
            return sb.toString();
        }

        private boolean isBlockScalarHeader(String s) {
            return s.equals("|") || s.equals("|-") || s.equals("|+")
                    || s.equals(">") || s.equals(">-") || s.equals(">+");
        }

        private Object parseInlineValue(String text) {
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                List<Object> list = new ArrayList<>();
                String inner = trimmed.substring(1, trimmed.length() - 1).trim();
                if (!inner.isEmpty()) {
                    for (String part : splitFlowTopLevel(inner, ',')) {
                        String p = part.trim();
                        if (!p.isEmpty()) {
                            list.add(parseInlineValue(p));
                        }
                    }
                }
                return list;
            }
            if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                Map<String, Object> map = new LinkedHashMap<>();
                String inner = trimmed.substring(1, trimmed.length() - 1).trim();
                if (!inner.isEmpty()) {
                    for (String part : splitFlowTopLevel(inner, ',')) {
                        String p = part.trim();
                        if (p.isEmpty()) {
                            continue;
                        }
                        int colon = findMappingColon(p);
                        if (colon < 0) {
                            throw new YamlJsonException("Invalid YAML flow mapping entry: " + p);
                        }
                        String k = unquoteKey(p.substring(0, colon).trim());
                        Object v = parseInlineValue(p.substring(colon + 1).trim());
                        map.put(k, v);
                    }
                }
                return map;
            }
            return parseScalar(trimmed);
        }

        private Object parseScalar(String s) {
            if (s.startsWith("\"") && s.endsWith("\"") && s.length() >= 2) {
                return unescapeDoubleQuoted(s.substring(1, s.length() - 1));
            }
            if (s.startsWith("'") && s.endsWith("'") && s.length() >= 2) {
                return s.substring(1, s.length() - 1).replace("''", "'");
            }
            if (s.equals("null") || s.equals("~") || s.equals("Null") || s.equals("NULL")) {
                return null;
            }
            if (s.equals("true") || s.equals("True") || s.equals("TRUE")) {
                return Boolean.TRUE;
            }
            if (s.equals("false") || s.equals("False") || s.equals("FALSE")) {
                return Boolean.FALSE;
            }
            if (s.matches("[-+]?[0-9]+")) {
                try {
                    return Long.parseLong(s);
                } catch (NumberFormatException ignored) {
                    return s;
                }
            }
            if (s.matches("[-+]?([0-9]+\\.[0-9]*|\\.[0-9]+)([eE][-+]?[0-9]+)?")
                    || s.matches("[-+]?[0-9]+[eE][-+]?[0-9]+")) {
                try {
                    return Double.parseDouble(s);
                } catch (NumberFormatException ignored) {
                    return s;
                }
            }
            return s;
        }

        private String unquoteKey(String rawKey) {
            if (rawKey.startsWith("\"") && rawKey.endsWith("\"") && rawKey.length() >= 2) {
                return unescapeDoubleQuoted(rawKey.substring(1, rawKey.length() - 1));
            }
            if (rawKey.startsWith("'") && rawKey.endsWith("'") && rawKey.length() >= 2) {
                return rawKey.substring(1, rawKey.length() - 1).replace("''", "'");
            }
            return rawKey;
        }

        private String unescapeDoubleQuoted(String s) {
            StringBuilder sb = new StringBuilder(s.length());
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '\\' && i + 1 < s.length()) {
                    char next = s.charAt(++i);
                    switch (next) {
                        case '"', '\\', '/' -> sb.append(next);
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'u' -> {
                            if (i + 4 < s.length()) {
                                String hex = s.substring(i + 1, i + 5);
                                sb.append((char) Integer.parseInt(hex, 16));
                                i += 4;
                            }
                        }
                        default -> sb.append(next);
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        private static String[] splitCodeAndComment(String line) {
            boolean inSingle = false;
            boolean inDouble = false;
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (inDouble) {
                    if (c == '\\') {
                        i++;
                    } else if (c == '"') {
                        inDouble = false;
                    }
                } else if (inSingle) {
                    if (c == '\'') {
                        if (i + 1 < line.length() && line.charAt(i + 1) == '\'') {
                            i++;
                        } else {
                            inSingle = false;
                        }
                    }
                } else {
                    if (c == '"') {
                        inDouble = true;
                    } else if (c == '\'') {
                        inSingle = true;
                    } else if (c == '#' && (i == 0 || line.charAt(i - 1) == ' ' || line.charAt(i - 1) == '\t')) {
                        return new String[]{line.substring(0, i), line.substring(i + 1).trim()};
                    }
                }
            }
            return new String[]{line, null};
        }

        private static int countLeadingSpaces(String line) {
            int i = 0;
            while (i < line.length() && line.charAt(i) == ' ') {
                i++;
            }
            return i;
        }

        private static int findMappingColon(String text) {
            boolean inSingle = false;
            boolean inDouble = false;
            int bracketDepth = 0;
            int braceDepth = 0;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (inDouble) {
                    if (c == '\\') {
                        i++;
                    } else if (c == '"') {
                        inDouble = false;
                    }
                } else if (inSingle) {
                    if (c == '\'') {
                        if (i + 1 < text.length() && text.charAt(i + 1) == '\'') {
                            i++;
                        } else {
                            inSingle = false;
                        }
                    }
                } else {
                    if (c == '"') {
                        inDouble = true;
                    } else if (c == '\'') {
                        inSingle = true;
                    } else if (c == '[') {
                        bracketDepth++;
                    } else if (c == ']') {
                        bracketDepth--;
                    } else if (c == '{') {
                        braceDepth++;
                    } else if (c == '}') {
                        braceDepth--;
                    } else if (c == ':' && bracketDepth == 0 && braceDepth == 0) {
                        if (i + 1 == text.length() || text.charAt(i + 1) == ' ' || text.charAt(i + 1) == '\t') {
                            return i;
                        }
                    }
                }
            }
            return -1;
        }

        private static List<String> splitFlowTopLevel(String s, char delimiter) {
            List<String> parts = new ArrayList<>();
            int start = 0;
            int depth = 0;
            boolean inSingle = false;
            boolean inDouble = false;
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (inDouble) {
                    if (c == '\\') {
                        i++;
                    } else if (c == '"') {
                        inDouble = false;
                    }
                } else if (inSingle) {
                    if (c == '\'') {
                        if (i + 1 < s.length() && s.charAt(i + 1) == '\'') {
                            i++;
                        } else {
                            inSingle = false;
                        }
                    }
                } else {
                    if (c == '"') {
                        inDouble = true;
                    } else if (c == '\'') {
                        inSingle = true;
                    } else if (c == '[' || c == '{') {
                        depth++;
                    } else if (c == ']' || c == '}') {
                        depth--;
                    } else if (c == delimiter && depth == 0) {
                        parts.add(s.substring(start, i));
                        start = i + 1;
                    }
                }
            }
            parts.add(s.substring(start));
            return parts;
        }
    }

    // ==================== RFC 8259 JSON Parser ====================

    private static final class JsonParser {
        private final String input;
        private int pos = 0;

        JsonParser(String input) {
            this.input = input;
        }

        Object parse() {
            skipWs();
            if (pos >= input.length()) {
                throw new YamlJsonException("Empty JSON input");
            }
            Object value = parseValue(0);
            skipWs();
            if (pos < input.length()) {
                throw new YamlJsonException("Unexpected trailing character at index " + pos);
            }
            return value;
        }

        private Object parseValue(int depth) {
            if (depth > 512) {
                throw new YamlJsonException("Maximum JSON nesting depth exceeded");
            }
            skipWs();
            if (pos >= input.length()) {
                throw new YamlJsonException("Unexpected end of JSON input");
            }
            char c = input.charAt(pos);
            return switch (c) {
                case '{' -> parseObject(depth + 1);
                case '[' -> parseArray(depth + 1);
                case '"' -> parseString();
                case 't' -> expectLiteral("true", Boolean.TRUE);
                case 'f' -> expectLiteral("false", Boolean.FALSE);
                case 'n' -> expectLiteral("null", null);
                default -> {
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        yield parseNumber();
                    }
                    throw new YamlJsonException("Unexpected JSON character '" + c + "' at index " + pos);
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
                    throw new YamlJsonException("Expected JSON key string at index " + pos);
                }
                String key = parseString();
                skipWs();
                if (!peek(':')) {
                    throw new YamlJsonException("Expected ':' at index " + pos);
                }
                pos++;
                map.put(key, parseValue(depth));
                skipWs();
                if (peek(',')) {
                    pos++;
                } else if (peek('}')) {
                    pos++;
                    return map;
                } else {
                    throw new YamlJsonException("Expected ',' or '}' at index " + pos);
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
                    throw new YamlJsonException("Expected ',' or ']' at index " + pos);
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
                        throw new YamlJsonException("Unterminated escape in JSON string");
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
                                throw new YamlJsonException("Invalid unicode escape in JSON string");
                            }
                            String hex = input.substring(pos, pos + 4);
                            pos += 4;
                            try {
                                sb.append((char) Integer.parseInt(hex, 16));
                            } catch (NumberFormatException e) {
                                throw new YamlJsonException("Invalid unicode escape: \\u" + hex, e);
                            }
                        }
                        default -> throw new YamlJsonException("Invalid JSON escape: \\" + esc);
                    }
                } else if (c < 0x20) {
                    throw new YamlJsonException("Unescaped control character in JSON string");
                } else {
                    sb.append(c);
                }
            }
            throw new YamlJsonException("Unterminated JSON string");
        }

        private Object parseNumber() {
            int start = pos;
            if (peek('-')) {
                pos++;
            }
            if (pos >= input.length()) {
                throw new YamlJsonException("Invalid JSON number at index " + start);
            }
            if (input.charAt(pos) == '0') {
                pos++;
            } else if (input.charAt(pos) >= '1' && input.charAt(pos) <= '9') {
                while (pos < input.length() && Character.isDigit(input.charAt(pos))) {
                    pos++;
                }
            } else {
                throw new YamlJsonException("Invalid JSON number at index " + start);
            }
            boolean isFloat = false;
            if (peek('.')) {
                isFloat = true;
                pos++;
                if (pos >= input.length() || !Character.isDigit(input.charAt(pos))) {
                    throw new YamlJsonException("Invalid fraction in JSON number");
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
                    throw new YamlJsonException("Invalid exponent in JSON number");
                }
                while (pos < input.length() && Character.isDigit(input.charAt(pos))) {
                    pos++;
                }
            }
            String num = input.substring(start, pos);
            try {
                if (isFloat) {
                    return Double.parseDouble(num);
                }
                return Long.parseLong(num);
            } catch (NumberFormatException e) {
                return Double.parseDouble(num);
            }
        }

        private Object expectLiteral(String literal, Object value) {
            if (!input.startsWith(literal, pos)) {
                throw new YamlJsonException("Unexpected token at index " + pos);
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
    }
}
