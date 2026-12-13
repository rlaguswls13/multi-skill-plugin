package com.msp.fmt.yamlmultidoc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java 21 YAML multi-document ({@code ---} / {@code ...}) splitter, merger, and
 * anchor ({@code &name}), alias ({@code *name}), and merge-key ({@code <<: *alias}) resolver.
 *
 * <p>Anchors are strictly scoped per document so aliases never leak across document boundaries.
 * Resolved structures are deep-copied and use {@link LinkedHashMap} for deterministic key ordering.
 */
public final class YamlMultiDocSplitter {

    private YamlMultiDocSplitter() {
    }

    /**
     * Splits a YAML stream delimited by top-level {@code ---} and {@code ...} markers into
     * individual raw document strings. Markers inside block scalars ({@code |} / {@code >}) or
     * quoted strings are ignored.
     */
    public static List<String> splitRaw(String yamlStream) {
        Objects.requireNonNull(yamlStream, "yamlStream must not be null");
        String normalized = yamlStream.replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = normalized.split("\n", -1);

        List<String> docs = new ArrayList<>();
        List<String> current = new ArrayList<>();
        boolean inBlockScalar = false;
        int blockScalarParentIndent = -1;
        boolean insideDocument = true;

        for (String line : lines) {
            int indent = countLeadingSpaces(line);
            String trimmed = line.trim();

            if (inBlockScalar) {
                if (!trimmed.isEmpty() && indent <= blockScalarParentIndent) {
                    inBlockScalar = false;
                } else {
                    if (insideDocument) {
                        current.add(line);
                    }
                    continue;
                }
            }

            if (indent == 0 && isDocumentStartMarker(line)) {
                flushIfMeaningful(current, docs);
                current.clear();
                insideDocument = true;
                // Check if inline content follows "--- " on the same line (e.g. "--- scalar")
                String afterMarker = line.substring(3).trim();
                if (!afterMarker.isEmpty() && !afterMarker.startsWith("#")) {
                    current.add(afterMarker);
                }
                continue;
            }

            if (indent == 0 && isDocumentEndMarker(line)) {
                flushIfMeaningful(current, docs);
                current.clear();
                insideDocument = false;
                continue;
            }

            if (insideDocument) {
                current.add(line);
                if (opensBlockScalar(line)) {
                    inBlockScalar = true;
                    blockScalarParentIndent = indent;
                }
            }
        }

        flushIfMeaningful(current, docs);
        return docs;
    }

    /**
     * Merges multiple YAML documents back into a single multi-document YAML stream delimited by
     * {@code ---}.
     */
    public static String mergeRaw(List<String> documents) {
        Objects.requireNonNull(documents, "documents must not be null");
        StringBuilder sb = new StringBuilder();
        for (String doc : documents) {
            if (doc == null) {
                continue;
            }
            String cleaned = stripOuterMarkers(doc.replace("\r\n", "\n").replace('\r', '\n'));
            if (cleaned.isBlank()) {
                continue;
            }
            sb.append("---\n").append(cleaned);
            if (!cleaned.endsWith("\n")) {
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    /**
     * Parses a single YAML document into Java objects ({@link LinkedHashMap}, {@link ArrayList},
     * {@link String}, {@link Long}, {@link Double}, {@link Boolean}, or {@code null}) while
     * resolving anchors ({@code &name}), aliases ({@code *name}), and merge keys ({@code <<}).
     */
    public static Object parseDocument(String singleYamlDoc) {
        Objects.requireNonNull(singleYamlDoc, "singleYamlDoc must not be null");
        String cleaned = stripOuterMarkers(singleYamlDoc.replace("\r\n", "\n").replace('\r', '\n'));
        return new YamlDocParser(cleaned).parse();
    }

    /**
     * Splits a multi-document YAML stream and parses each document with isolated anchor scopes.
     */
    public static List<Object> parseAll(String yamlStream) {
        List<String> raws = splitRaw(yamlStream);
        List<Object> results = new ArrayList<>(raws.size());
        for (String raw : raws) {
            results.add(parseDocument(raw));
        }
        return results;
    }

    /**
     * Splits a multi-document YAML stream and returns indexed {@link YamlDocument} records
     * containing both the raw YAML content and the resolved object tree.
     */
    public static List<YamlDocument> splitAndResolve(String yamlStream) {
        List<String> raws = splitRaw(yamlStream);
        List<YamlDocument> docs = new ArrayList<>(raws.size());
        for (int i = 0; i < raws.size(); i++) {
            String raw = raws.get(i);
            docs.add(new YamlDocument(i, raw, parseDocument(raw)));
        }
        return docs;
    }

    private static boolean isDocumentStartMarker(String line) {
        if (!line.startsWith("---")) {
            return false;
        }
        return line.length() == 3 || line.charAt(3) == ' ' || line.charAt(3) == '\t';
    }

    private static boolean isDocumentEndMarker(String line) {
        if (!line.startsWith("...")) {
            return false;
        }
        if (line.length() == 3) {
            return true;
        }
        String rest = line.substring(3).trim();
        return rest.isEmpty() || rest.startsWith("#");
    }

    private static boolean opensBlockScalar(String line) {
        String withoutComment = stripInlineComment(line).trim();
        if (withoutComment.isEmpty()) {
            return false;
        }
        int colon = findMappingColon(withoutComment);
        String tail = colon >= 0 ? withoutComment.substring(colon + 1).trim() : withoutComment;
        // Strip leading anchor if present (e.g. "text: &a |")
        if (tail.startsWith("&")) {
            int sp = findWhitespace(tail);
            tail = sp >= 0 ? tail.substring(sp).trim() : "";
        }
        return tail.equals("|") || tail.equals("|-") || tail.equals("|+")
                || tail.equals(">") || tail.equals(">-") || tail.equals(">+");
    }

    private static void flushIfMeaningful(List<String> lines, List<String> docs) {
        boolean hasContent = false;
        for (String line : lines) {
            String t = line.trim();
            if (!t.isEmpty() && !t.startsWith("#")) {
                hasContent = true;
                break;
            }
        }
        if (!hasContent) {
            return;
        }
        int start = 0;
        while (start < lines.size() && lines.get(start).trim().isEmpty()) {
            start++;
        }
        int end = lines.size() - 1;
        while (end >= start && lines.get(end).trim().isEmpty()) {
            end--;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = start; i <= end; i++) {
            if (i > start) {
                sb.append('\n');
            }
            sb.append(lines.get(i));
        }
        docs.add(sb.toString());
    }

    private static String stripOuterMarkers(String doc) {
        String[] lines = doc.split("\n", -1);
        int start = 0;
        int end = lines.length - 1;
        while (start <= end && lines[start].trim().isEmpty()) {
            start++;
        }
        if (start <= end && isDocumentStartMarker(lines[start])) {
            start++;
        }
        while (end >= start && lines[end].trim().isEmpty()) {
            end--;
        }
        if (end >= start && isDocumentEndMarker(lines[end])) {
            end--;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = start; i <= end; i++) {
            if (i > start) {
                sb.append('\n');
            }
            sb.append(lines[i]);
        }
        return sb.toString();
    }

    private static int countLeadingSpaces(String line) {
        int i = 0;
        while (i < line.length() && line.charAt(i) == ' ') {
            i++;
        }
        return i;
    }

    private static int findWhitespace(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == ' ' || s.charAt(i) == '\t') {
                return i;
            }
        }
        return -1;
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

    private static String stripInlineComment(String line) {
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
                    return line.substring(0, i);
                }
            }
        }
        return line;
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

    private static final class YamlDocParser {
        private final String[] lines;
        private int idx = 0;
        private final Map<String, Object> anchors = new HashMap<>();

        YamlDocParser(String content) {
            this.lines = content.isEmpty() ? new String[0] : content.split("\n", -1);
        }

        Object parse() {
            skipIgnorable();
            if (idx >= lines.length) {
                return null;
            }
            int baseIndent = countLeadingSpaces(lines[idx]);
            String trimmed = stripInlineComment(lines[idx]).trim();
            if (trimmed.startsWith("- ") || trimmed.equals("-")) {
                return parseBlockSequence(baseIndent);
            }
            if (findMappingColon(trimmed) >= 0) {
                return parseBlockMapping(baseIndent);
            }
            idx++;
            return parseInlineValue(trimmed);
        }

        private Map<String, Object> parseBlockMapping(int indent) {
            Map<String, Object> map = new LinkedHashMap<>();
            Set<String> explicitKeys = new HashSet<>();

            while (true) {
                skipIgnorable();
                if (idx >= lines.length) {
                    break;
                }
                int lineIndent = countLeadingSpaces(lines[idx]);
                if (lineIndent < indent) {
                    break;
                }
                if (lineIndent > indent) {
                    throw new YamlMultiDocException("Unexpected indentation at line " + (idx + 1));
                }
                String rawLine = lines[idx];
                String content = stripInlineComment(rawLine).trim();
                if (content.startsWith("- ") || content.equals("-")) {
                    break;
                }
                int colon = findMappingColon(content);
                if (colon < 0) {
                    throw new YamlMultiDocException("Expected mapping key: value at line " + (idx + 1));
                }

                String rawKey = content.substring(0, colon).trim();
                String key = unquoteKey(rawKey);
                String rest = content.substring(colon + 1).trim();
                idx++;

                String anchorName = null;
                if (rest.startsWith("&")) {
                    int sp = findWhitespace(rest);
                    if (sp < 0) {
                        anchorName = rest.substring(1);
                        rest = "";
                    } else {
                        anchorName = rest.substring(1, sp);
                        rest = rest.substring(sp).trim();
                    }
                    if (anchorName.isEmpty()) {
                        throw new YamlMultiDocException("Empty anchor name at line " + idx);
                    }
                }

                Object value;
                if (rest.isEmpty()) {
                    value = parseNestedValue(indent);
                } else if (isBlockScalarHeader(rest)) {
                    value = parseBlockScalar(rest, indent);
                } else {
                    value = parseInlineValue(rest);
                }

                if (anchorName != null) {
                    anchors.put(anchorName, deepCopy(value));
                }

                if ("<<".equals(key)) {
                    applyMergeKey(map, explicitKeys, value);
                } else {
                    map.put(key, value);
                    explicitKeys.add(key);
                }
            }
            return map;
        }

        private List<Object> parseBlockSequence(int indent) {
            List<Object> list = new ArrayList<>();
            while (true) {
                skipIgnorable();
                if (idx >= lines.length) {
                    break;
                }
                int lineIndent = countLeadingSpaces(lines[idx]);
                if (lineIndent < indent) {
                    break;
                }
                if (lineIndent > indent) {
                    throw new YamlMultiDocException("Unexpected sequence indentation at line " + (idx + 1));
                }
                String content = stripInlineComment(lines[idx]).trim();
                if (!content.startsWith("- ") && !content.equals("-")) {
                    break;
                }
                String rest = content.length() > 1 ? content.substring(1).trim() : "";
                idx++;

                String anchorName = null;
                if (rest.startsWith("&")) {
                    int sp = findWhitespace(rest);
                    if (sp < 0) {
                        anchorName = rest.substring(1);
                        rest = "";
                    } else {
                        anchorName = rest.substring(1, sp);
                        rest = rest.substring(sp).trim();
                    }
                }

                Object item;
                if (rest.isEmpty()) {
                    item = parseNestedValue(indent);
                } else if (isBlockScalarHeader(rest)) {
                    item = parseBlockScalar(rest, indent);
                } else if (findMappingColon(rest) >= 0 && !rest.startsWith("{") && !rest.startsWith("[")) {
                    // Inline mapping start on same line as "-": e.g. "- name: foo\n  port: 80"
                    int itemIndent = indent + 2;
                    Map<String, Object> itemMap = new LinkedHashMap<>();
                    Set<String> explicitKeys = new HashSet<>();
                    int colon = findMappingColon(rest);
                    String firstKey = unquoteKey(rest.substring(0, colon).trim());
                    String firstRest = rest.substring(colon + 1).trim();
                    Object firstVal = firstRest.isEmpty() ? parseNestedValue(itemIndent) : parseInlineValue(firstRest);
                    if ("<<".equals(firstKey)) {
                        applyMergeKey(itemMap, explicitKeys, firstVal);
                    } else {
                        itemMap.put(firstKey, firstVal);
                        explicitKeys.add(firstKey);
                    }
                    // Continue reading sibling keys at >= itemIndent
                    skipIgnorable();
                    if (idx < lines.length && countLeadingSpaces(lines[idx]) >= itemIndent) {
                        Map<String, Object> more = parseBlockMapping(countLeadingSpaces(lines[idx]));
                        for (Map.Entry<String, Object> e : more.entrySet()) {
                            itemMap.put(e.getKey(), e.getValue());
                        }
                    }
                    item = itemMap;
                } else {
                    item = parseInlineValue(rest);
                }

                if (anchorName != null) {
                    anchors.put(anchorName, deepCopy(item));
                }
                list.add(item);
            }
            return list;
        }

        private Object parseNestedValue(int parentIndent) {
            skipIgnorable();
            if (idx >= lines.length) {
                return null;
            }
            int nextIndent = countLeadingSpaces(lines[idx]);
            String nextTrimmed = stripInlineComment(lines[idx]).trim();
            // YAML allows sequence items at the same indent as the mapping key (e.g. "items:\n- a")
            if (nextIndent == parentIndent && (nextTrimmed.startsWith("- ") || nextTrimmed.equals("-"))) {
                return parseBlockSequence(nextIndent);
            }
            if (nextIndent <= parentIndent) {
                return null;
            }
            if (nextTrimmed.startsWith("- ") || nextTrimmed.equals("-")) {
                return parseBlockSequence(nextIndent);
            }
            if (findMappingColon(nextTrimmed) >= 0) {
                return parseBlockMapping(nextIndent);
            }
            idx++;
            return parseInlineValue(nextTrimmed);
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

            // Trim trailing blank lines unless keep ('+')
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

        private boolean isBlockScalarHeader(String s) {
            return s.equals("|") || s.equals("|-") || s.equals("|+")
                    || s.equals(">") || s.equals(">-") || s.equals(">+");
        }

        @SuppressWarnings("unchecked")
        private void applyMergeKey(Map<String, Object> target, Set<String> explicitKeys, Object mergeVal) {
            if (mergeVal instanceof Map<?, ?> m) {
                mergeInto(target, explicitKeys, (Map<String, Object>) m);
            } else if (mergeVal instanceof List<?> list) {
                for (Object elem : list) {
                    if (!(elem instanceof Map<?, ?> m)) {
                        throw new YamlMultiDocException("Merge key '<<' sequence elements must be mappings");
                    }
                    mergeInto(target, explicitKeys, (Map<String, Object>) m);
                }
            } else {
                throw new YamlMultiDocException("Merge key '<<' value must be a mapping or sequence of mappings");
            }
        }

        private void mergeInto(Map<String, Object> target, Set<String> explicitKeys, Map<String, Object> source) {
            for (Map.Entry<String, Object> entry : source.entrySet()) {
                String k = entry.getKey();
                if (!explicitKeys.contains(k) && !target.containsKey(k)) {
                    target.put(k, deepCopy(entry.getValue()));
                }
            }
        }

        private Object parseInlineValue(String text) {
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            if (trimmed.startsWith("*")) {
                String alias = trimmed.substring(1).trim();
                if (!anchors.containsKey(alias)) {
                    throw new YamlMultiDocException("Undefined YAML alias: *" + alias);
                }
                return deepCopy(anchors.get(alias));
            }
            if (trimmed.startsWith("&")) {
                int sp = findWhitespace(trimmed);
                if (sp < 0) {
                    throw new YamlMultiDocException("Anchor without value: " + trimmed);
                }
                String anchorName = trimmed.substring(1, sp);
                Object val = parseInlineValue(trimmed.substring(sp + 1));
                anchors.put(anchorName, deepCopy(val));
                return val;
            }
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                return parseFlowList(trimmed.substring(1, trimmed.length() - 1));
            }
            if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                return parseFlowMap(trimmed.substring(1, trimmed.length() - 1));
            }
            return parseScalar(trimmed);
        }

        private List<Object> parseFlowList(String inner) {
            List<Object> list = new ArrayList<>();
            if (inner.trim().isEmpty()) {
                return list;
            }
            for (String part : splitFlowTopLevel(inner, ',')) {
                String p = part.trim();
                if (!p.isEmpty()) {
                    list.add(parseInlineValue(p));
                }
            }
            return list;
        }

        private Map<String, Object> parseFlowMap(String inner) {
            Map<String, Object> map = new LinkedHashMap<>();
            Set<String> explicitKeys = new HashSet<>();
            if (inner.trim().isEmpty()) {
                return map;
            }
            for (String part : splitFlowTopLevel(inner, ',')) {
                String p = part.trim();
                if (p.isEmpty()) {
                    continue;
                }
                int colon = findMappingColon(p);
                if (colon < 0) {
                    throw new YamlMultiDocException("Invalid flow mapping entry: " + p);
                }
                String k = unquoteKey(p.substring(0, colon).trim());
                Object v = parseInlineValue(p.substring(colon + 1).trim());
                if ("<<".equals(k)) {
                    applyMergeKey(map, explicitKeys, v);
                } else {
                    map.put(k, v);
                    explicitKeys.add(k);
                }
            }
            return map;
        }

        private List<String> splitFlowTopLevel(String s, char delimiter) {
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
                        default -> sb.append(next);
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        private void skipIgnorable() {
            while (idx < lines.length) {
                String t = lines[idx].trim();
                if (t.isEmpty() || t.startsWith("#")) {
                    idx++;
                } else {
                    break;
                }
            }
        }
    }
}
