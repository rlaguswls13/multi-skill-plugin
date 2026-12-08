package com.msp.fmt.toml;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java 21 TOML v1.0.0 core parser supporting tables ({@code [section]}), dotted keys,
 * basic/literal strings, integers (dec/hex/oct/bin), floats, booleans, inline/multiline arrays,
 * inline tables, and comments.
 */
public final class TomlParser {

    private final String input;
    private final int length;
    private int pos;
    private int line = 1;

    private TomlParser(String input) {
        this.input = Objects.requireNonNull(input, "toml input must not be null");
        this.length = input.length();
    }

    public static Map<String, Object> parse(String toml) {
        return new TomlParser(toml).parseDocument();
    }

    private Map<String, Object> parseDocument() {
        Map<String, Object> root = new LinkedHashMap<>();
        Map<String, Object> currentTable = root;
        Set<List<String>> definedTables = new HashSet<>();

        while (pos < length) {
            skipWhitespaceAndComments(true);
            if (pos >= length) {
                break;
            }
            char c = peek();
            if (c == '[') {
                advance();
                List<String> tablePath = parseKeyPath();
                skipInlineWhitespace();
                if (pos >= length || peek() != ']') {
                    throw new TomlParseException("Expected closing ']' for table header", line);
                }
                advance();
                expectEndOfLine();
                if (!definedTables.add(List.copyOf(tablePath))) {
                    throw new TomlParseException("Duplicate table definition: " + String.join(".", tablePath), line);
                }
                currentTable = navigateOrCreateTable(root, tablePath);
            } else {
                List<String> keyPath = parseKeyPath();
                skipInlineWhitespace();
                if (pos >= length || peek() != '=') {
                    throw new TomlParseException("Expected '=' after key", line);
                }
                advance();
                skipInlineWhitespace();
                Object value = parseValue();
                expectEndOfLine();
                assignValue(currentTable, keyPath, value);
            }
        }
        return root;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> navigateOrCreateTable(Map<String, Object> root, List<String> path) {
        Map<String, Object> current = root;
        for (String segment : path) {
            Object existing = current.get(segment);
            if (existing == null) {
                Map<String, Object> next = new LinkedHashMap<>();
                current.put(segment, next);
                current = next;
            } else if (existing instanceof Map<?, ?> map) {
                current = (Map<String, Object>) map;
            } else {
                throw new TomlParseException("Cannot redefine non-table key '" + segment + "' as table", line);
            }
        }
        return current;
    }

    @SuppressWarnings("unchecked")
    private void assignValue(Map<String, Object> table, List<String> keyPath, Object value) {
        Map<String, Object> current = table;
        for (int i = 0; i < keyPath.size() - 1; i++) {
            String segment = keyPath.get(i);
            Object existing = current.get(segment);
            if (existing == null) {
                Map<String, Object> next = new LinkedHashMap<>();
                current.put(segment, next);
                current = next;
            } else if (existing instanceof Map<?, ?> map) {
                current = (Map<String, Object>) map;
            } else {
                throw new TomlParseException("Cannot assign dotted key through non-table '" + segment + "'", line);
            }
        }
        String leaf = keyPath.get(keyPath.size() - 1);
        if (current.containsKey(leaf)) {
            throw new TomlParseException("Duplicate key '" + leaf + "'", line);
        }
        current.put(leaf, value);
    }

    private List<String> parseKeyPath() {
        List<String> segments = new ArrayList<>();
        while (true) {
            skipInlineWhitespace();
            segments.add(parseKeySegment());
            skipInlineWhitespace();
            if (pos < length && peek() == '.') {
                advance();
            } else {
                break;
            }
        }
        return segments;
    }

    private String parseKeySegment() {
        if (pos >= length) {
            throw new TomlParseException("Unexpected end of input while parsing key", line);
        }
        char c = peek();
        if (c == '"') {
            return parseBasicString();
        }
        if (c == '\'') {
            return parseLiteralString();
        }
        int start = pos;
        while (pos < length && isBareKeyChar(peek())) {
            advance();
        }
        if (pos == start) {
            throw new TomlParseException("Invalid key character '" + c + "'", line);
        }
        return input.substring(start, pos);
    }

    private Object parseValue() {
        if (pos >= length) {
            throw new TomlParseException("Expected value before end of input", line);
        }
        char c = peek();
        if (c == '"') {
            return parseBasicString();
        }
        if (c == '\'') {
            return parseLiteralString();
        }
        if (c == '[') {
            return parseArray();
        }
        if (c == '{') {
            return parseInlineTable();
        }
        return parsePrimitive();
    }

    private String parseBasicString() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (pos < length) {
            char c = advance();
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\n' || c == '\r') {
                throw new TomlParseException("Unterminated basic string", line);
            }
            if (c == '\\') {
                if (pos >= length) {
                    throw new TomlParseException("Unterminated escape sequence", line);
                }
                char esc = advance();
                switch (esc) {
                    case 'b' -> sb.append('\b');
                    case 't' -> sb.append('\t');
                    case 'n' -> sb.append('\n');
                    case 'f' -> sb.append('\f');
                    case 'r' -> sb.append('\r');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case 'u' -> sb.append(parseUnicodeEscape(4));
                    case 'U' -> sb.append(parseUnicodeEscape(8));
                    default -> throw new TomlParseException("Unknown escape sequence '\\" + esc + "'", line);
                }
            } else {
                sb.append(c);
            }
        }
        throw new TomlParseException("Unterminated basic string", line);
    }

    private String parseUnicodeEscape(int hexDigits) {
        if (pos + hexDigits > length) {
            throw new TomlParseException("Incomplete unicode escape", line);
        }
        String hex = input.substring(pos, pos + hexDigits);
        pos += hexDigits;
        try {
            int codePoint = Integer.parseInt(hex, 16);
            if (!Character.isValidCodePoint(codePoint) || (codePoint >= 0xD800 && codePoint <= 0xDFFF)) {
                throw new TomlParseException("Invalid unicode scalar value: " + hex, line);
            }
            return new String(Character.toChars(codePoint));
        } catch (NumberFormatException e) {
            throw new TomlParseException("Invalid hex in unicode escape: " + hex, line, e);
        }
    }

    private String parseLiteralString() {
        expect('\'');
        StringBuilder sb = new StringBuilder();
        while (pos < length) {
            char c = advance();
            if (c == '\'') {
                return sb.toString();
            }
            if (c == '\n' || c == '\r') {
                throw new TomlParseException("Unterminated literal string", line);
            }
            sb.append(c);
        }
        throw new TomlParseException("Unterminated literal string", line);
    }

    private List<Object> parseArray() {
        expect('[');
        List<Object> list = new ArrayList<>();
        while (true) {
            skipWhitespaceAndComments(true);
            if (pos >= length) {
                throw new TomlParseException("Unterminated array", line);
            }
            if (peek() == ']') {
                advance();
                return list;
            }
            list.add(parseValue());
            skipWhitespaceAndComments(true);
            if (pos >= length) {
                throw new TomlParseException("Unterminated array", line);
            }
            char next = peek();
            if (next == ',') {
                advance();
            } else if (next == ']') {
                advance();
                return list;
            } else {
                throw new TomlParseException("Expected ',' or ']' in array, found '" + next + "'", line);
            }
        }
    }

    private Map<String, Object> parseInlineTable() {
        expect('{');
        Map<String, Object> table = new LinkedHashMap<>();
        skipInlineWhitespace();
        if (pos < length && peek() == '}') {
            advance();
            return table;
        }
        while (true) {
            skipInlineWhitespace();
            List<String> keyPath = parseKeyPath();
            skipInlineWhitespace();
            if (pos >= length || peek() != '=') {
                throw new TomlParseException("Expected '=' in inline table", line);
            }
            advance();
            skipInlineWhitespace();
            Object value = parseValue();
            assignValue(table, keyPath, value);
            skipInlineWhitespace();
            if (pos >= length) {
                throw new TomlParseException("Unterminated inline table", line);
            }
            char next = peek();
            if (next == ',') {
                advance();
            } else if (next == '}') {
                advance();
                return table;
            } else {
                throw new TomlParseException("Expected ',' or '}' in inline table", line);
            }
        }
    }

    private Object parsePrimitive() {
        int start = pos;
        while (pos < length) {
            char c = peek();
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == '#' || c == ',' || c == ']' || c == '}') {
                break;
            }
            advance();
        }
        String raw = input.substring(start, pos);
        if (raw.isEmpty()) {
            throw new TomlParseException("Empty value", line);
        }
        if ("true".equals(raw)) {
            return Boolean.TRUE;
        }
        if ("false".equals(raw)) {
            return Boolean.FALSE;
        }
        if ("inf".equals(raw) || "+inf".equals(raw)) {
            return Double.POSITIVE_INFINITY;
        }
        if ("-inf".equals(raw)) {
            return Double.NEGATIVE_INFINITY;
        }
        if ("nan".equals(raw) || "+nan".equals(raw) || "-nan".equals(raw)) {
            return Double.NaN;
        }
        return parseNumber(raw);
    }

    private Number parseNumber(String raw) {
        if (raw.startsWith("_") || raw.endsWith("_") || raw.contains("__")) {
            throw new TomlParseException("Invalid underscore placement in number: " + raw, line);
        }
        if (raw.startsWith("0x") || raw.startsWith("0o") || raw.startsWith("0b")) {
            int radix = switch (raw.charAt(1)) {
                case 'x' -> 16;
                case 'o' -> 8;
                case 'b' -> 2;
                default -> throw new IllegalStateException();
            };
            String digits = raw.substring(2).replace("_", "");
            if (digits.isEmpty() || raw.charAt(2) == '_') {
                throw new TomlParseException("Invalid prefixed integer: " + raw, line);
            }
            try {
                return Long.parseLong(digits, radix);
            } catch (NumberFormatException e) {
                throw new TomlParseException("Invalid integer: " + raw, line, e);
            }
        }
        boolean isFloat = raw.indexOf('.') >= 0 || raw.indexOf('e') >= 0 || raw.indexOf('E') >= 0;
        String clean = raw.replace("_", "");
        if (isFloat) {
            if (raw.contains("._") || raw.contains("_.") || raw.endsWith(".") || raw.startsWith(".")) {
                throw new TomlParseException("Invalid float syntax: " + raw, line);
            }
            try {
                return Double.parseDouble(clean);
            } catch (NumberFormatException e) {
                throw new TomlParseException("Invalid float: " + raw, line, e);
            }
        }
        String unsigned = (clean.startsWith("+") || clean.startsWith("-")) ? clean.substring(1) : clean;
        if (unsigned.length() > 1 && unsigned.startsWith("0")) {
            throw new TomlParseException("Leading zeros are not allowed in TOML integers: " + raw, line);
        }
        try {
            return Long.parseLong(clean);
        } catch (NumberFormatException e) {
            throw new TomlParseException("Invalid integer: " + raw, line, e);
        }
    }

    private void expectEndOfLine() {
        skipInlineWhitespace();
        if (pos < length && peek() == '#') {
            skipComment();
        }
        if (pos < length) {
            char c = peek();
            if (c == '\r') {
                advance();
                if (pos < length && peek() == '\n') {
                    advance();
                }
                line++;
            } else if (c == '\n') {
                advance();
                line++;
            } else {
                throw new TomlParseException("Unexpected trailing character '" + c + "'", line);
            }
        }
    }

    private void skipWhitespaceAndComments(boolean allowNewlines) {
        while (pos < length) {
            char c = peek();
            if (c == ' ' || c == '\t') {
                advance();
            } else if (c == '#') {
                skipComment();
            } else if (allowNewlines && c == '\r') {
                advance();
                if (pos < length && peek() == '\n') {
                    advance();
                }
                line++;
            } else if (allowNewlines && c == '\n') {
                advance();
                line++;
            } else {
                break;
            }
        }
    }

    private void skipInlineWhitespace() {
        while (pos < length && (peek() == ' ' || peek() == '\t')) {
            advance();
        }
    }

    private void skipComment() {
        while (pos < length && peek() != '\n' && peek() != '\r') {
            advance();
        }
    }

    private void expect(char expected) {
        if (pos >= length || peek() != expected) {
            throw new TomlParseException("Expected '" + expected + "'", line);
        }
        advance();
    }

    private char peek() {
        return input.charAt(pos);
    }

    private char advance() {
        return input.charAt(pos++);
    }

    private static boolean isBareKeyChar(char c) {
        return (c >= 'A' && c <= 'Z')
                || (c >= 'a' && c <= 'z')
                || (c >= '0' && c <= '9')
                || c == '_'
                || c == '-';
    }
}
