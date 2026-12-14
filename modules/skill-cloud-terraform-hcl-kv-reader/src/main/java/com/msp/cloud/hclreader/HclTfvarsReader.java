package com.msp.cloud.hclreader;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 lightweight Terraform {@code .tfvars} / HCL key-value reader supporting
 * strings, numbers, booleans, lists ({@code [...]}), flat maps ({@code { k = v }}), and {@code #}/{@code //} comments.
 */
public final class HclTfvarsReader {

    private final String src;
    private int pos;

    private HclTfvarsReader(String src) { this.src = src; }

    public static Map<String, Object> parse(String hclText) {
        Objects.requireNonNull(hclText, "hclText");
        return new HclTfvarsReader(hclText).parseAssignments(false);
    }

    private Map<String, Object> parseAssignments(boolean insideBraces) {
        Map<String, Object> map = new LinkedHashMap<>();
        while (true) {
            skipWsAndComments();
            if (pos >= src.length()) break;
            if (insideBraces && src.charAt(pos) == '}') { pos++; break; }
            String key = readKey();
            skipWsAndComments();
            if (pos >= src.length() || src.charAt(pos) != '=') {
                throw new IllegalArgumentException("Expected '=' after key '" + key + "' at pos " + pos);
            }
            pos++;
            Object val = readValue();
            map.put(key, val);
            skipWsAndComments();
            if (pos < src.length() && src.charAt(pos) == ',') pos++;
        }
        return map;
    }

    private String readKey() {
        skipWsAndComments();
        if (pos < src.length() && src.charAt(pos) == '"') return readQuotedString();
        int start = pos;
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (Character.isLetterOrDigit(c) || c == '_' || c == '-') pos++;
            else break;
        }
        if (pos == start) throw new IllegalArgumentException("Expected HCL key at pos " + pos);
        return src.substring(start, pos);
    }

    private Object readValue() {
        skipWsAndComments();
        if (pos >= src.length()) throw new IllegalArgumentException("Expected HCL value");
        char c = src.charAt(pos);
        if (c == '"') return readQuotedString();
        if (c == '[') return readList();
        if (c == '{') { pos++; return parseAssignments(true); }
        int start = pos;
        while (pos < src.length()) {
            char ch = src.charAt(pos);
            if (Character.isWhitespace(ch) || ch == ',' || ch == ']' || ch == '}' || ch == '#') break;
            pos++;
        }
        String raw = src.substring(start, pos);
        if (raw.equals("true")) return Boolean.TRUE;
        if (raw.equals("false")) return Boolean.FALSE;
        if (raw.equals("null")) return null;
        if (raw.matches("-?\\d+")) return Long.parseLong(raw);
        if (raw.matches("-?\\d+\\.\\d+")) return Double.parseDouble(raw);
        return raw;
    }

    private List<Object> readList() {
        pos++; // '['
        List<Object> list = new ArrayList<>();
        while (true) {
            skipWsAndComments();
            if (pos >= src.length()) throw new IllegalArgumentException("Unterminated HCL list");
            if (src.charAt(pos) == ']') { pos++; break; }
            list.add(readValue());
            skipWsAndComments();
            if (pos < src.length() && src.charAt(pos) == ',') pos++;
        }
        return list;
    }

    private String readQuotedString() {
        pos++; // '"'
        StringBuilder sb = new StringBuilder();
        while (pos < src.length()) {
            char c = src.charAt(pos++);
            if (c == '\\' && pos < src.length()) {
                char n = src.charAt(pos++);
                switch (n) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    default -> sb.append(n);
                }
            } else if (c == '"') {
                return sb.toString();
            } else {
                sb.append(c);
            }
        }
        throw new IllegalArgumentException("Unterminated quoted string");
    }

    private void skipWsAndComments() {
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (Character.isWhitespace(c)) { pos++; }
            else if (c == '#' || src.startsWith("//", pos)) {
                int nl = src.indexOf('\n', pos);
                pos = nl < 0 ? src.length() : nl + 1;
            } else break;
        }
    }
}
