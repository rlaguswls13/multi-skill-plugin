package com.msp.fmt.json5;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Zero-dependency JSON5 / JSONC lenient parser in pure Java 21.
 *
 * <p>Supports:
 * <ul>
 *   <li>Single-line ({@code //}) and multi-line ({@code /* ... *&#47;}) comments</li>
 *   <li>Trailing commas in objects and arrays</li>
 *   <li>Single-quoted and double-quoted strings, multi-line continuations, hex and Unicode escapes</li>
 *   <li>Unquoted ECMAScript identifier object keys</li>
 *   <li>Hexadecimal integers ({@code 0xFF}), leading/trailing decimal points ({@code .5}, {@code 5.}), explicit {@code +} sign, {@code Infinity}, {@code NaN}</li>
 * </ul>
 */
public final class Json5Parser {

    private static final int DEFAULT_MAX_DEPTH = 512;

    private final String input;
    private final int length;
    private final int maxDepth;
    private int pos;
    private int line = 1;
    private int col = 1;
    private int depth;

    private Json5Parser(String input, int maxDepth) {
        this.input = Objects.requireNonNull(input, "input must not be null");
        this.length = input.length();
        this.maxDepth = maxDepth;
    }

    /**
     * Parses any JSON5 value (object, array, string, number, boolean, or null).
     */
    public static Object parse(String json5) {
        return parse(json5, DEFAULT_MAX_DEPTH);
    }

    /**
     * Parses any JSON5 value with a custom maximum nesting depth guard.
     */
    public static Object parse(String json5, int maxDepth) {
        if (maxDepth < 1) {
            throw new IllegalArgumentException("maxDepth must be >= 1");
        }
        Json5Parser parser = new Json5Parser(json5, maxDepth);
        parser.skipWhitespaceAndComments();
        if (parser.isEof()) {
            throw parser.error("Empty JSON5 input");
        }
        Object value = parser.parseValue();
        parser.skipWhitespaceAndComments();
        if (!parser.isEof()) {
            throw parser.error("Unexpected trailing character '" + parser.peek() + "'");
        }
        return value;
    }

    /**
     * Parses a JSON5 input expected to have an object at the root.
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String json5) {
        Object value = parse(json5);
        if (!(value instanceof Map<?, ?> map)) {
            throw new Json5ParseException("Expected root JSON5 object but found " + typeName(value), 1, 1);
        }
        return (Map<String, Object>) map;
    }

    /**
     * Parses a JSON5 input expected to have an array at the root.
     */
    @SuppressWarnings("unchecked")
    public static List<Object> parseArray(String json5) {
        Object value = parse(json5);
        if (!(value instanceof List<?> list)) {
            throw new Json5ParseException("Expected root JSON5 array but found " + typeName(value), 1, 1);
        }
        return (List<Object>) list;
    }

    private Object parseValue() {
        skipWhitespaceAndComments();
        if (isEof()) {
            throw error("Unexpected end of input while expecting a value");
        }
        char ch = peek();
        return switch (ch) {
            case '{' -> parseObjectInternal();
            case '[' -> parseArrayInternal();
            case '"', '\'' -> parseString();
            case 't' -> parseLiteral("true", Boolean.TRUE);
            case 'f' -> parseLiteral("false", Boolean.FALSE);
            case 'n' -> parseLiteral("null", null);
            case 'I' -> parseLiteral("Infinity", Double.POSITIVE_INFINITY);
            case 'N' -> parseLiteral("NaN", Double.NaN);
            case '+', '-', '.', '0', '1', '2', '3', '4', '5', '6', '7', '8', '9' -> parseNumber();
            default -> throw error("Unexpected character '" + ch + "'");
        };
    }

    private Map<String, Object> parseObjectInternal() {
        enterContainer();
        consume('{');
        Map<String, Object> map = new LinkedHashMap<>();
        skipWhitespaceAndComments();
        if (match('}')) {
            leaveContainer();
            return map;
        }
        while (true) {
            skipWhitespaceAndComments();
            if (match('}')) {
                // Trailing comma allowed
                break;
            }
            String key = parseObjectKey();
            skipWhitespaceAndComments();
            if (!match(':')) {
                throw error("Expected ':' after object key '" + key + "'");
            }
            Object value = parseValue();
            map.put(key, value);
            skipWhitespaceAndComments();
            if (match(',')) {
                continue;
            }
            if (match('}')) {
                break;
            }
            throw error("Expected ',' or '}' in object");
        }
        leaveContainer();
        return map;
    }

    private String parseObjectKey() {
        if (isEof()) {
            throw error("Unexpected end of input while expecting object key");
        }
        char ch = peek();
        if (ch == '"' || ch == '\'') {
            return parseString();
        }
        return parseIdentifier();
    }

    private String parseIdentifier() {
        int startLine = line;
        int startCol = col;
        StringBuilder sb = new StringBuilder();
        char first = parseIdentifierChar(true);
        sb.append(first);
        while (!isEof()) {
            char ch = peek();
            if (ch == '\\') {
                sb.append(parseIdentifierUnicodeEscape(false));
            } else if (isIdentifierPart(ch)) {
                sb.append(advance());
            } else {
                break;
            }
        }
        if (sb.isEmpty()) {
            throw new Json5ParseException("Expected object key identifier", startLine, startCol);
        }
        return sb.toString();
    }

    private char parseIdentifierChar(boolean start) {
        char ch = peek();
        if (ch == '\\') {
            return parseIdentifierUnicodeEscape(start);
        }
        if (start ? isIdentifierStart(ch) : isIdentifierPart(ch)) {
            return advance();
        }
        throw error("Invalid identifier character '" + ch + "'");
    }

    private char parseIdentifierUnicodeEscape(boolean start) {
        consume('\\');
        if (isEof() || advance() != 'u') {
            throw error("Only \\uXXXX escapes are allowed in unquoted identifiers");
        }
        char decoded = (char) parseHexDigits(4);
        if (start ? !isIdentifierStart(decoded) : !isIdentifierPart(decoded)) {
            throw error("Escaped character is not a valid identifier character");
        }
        return decoded;
    }

    private List<Object> parseArrayInternal() {
        enterContainer();
        consume('[');
        List<Object> list = new ArrayList<>();
        skipWhitespaceAndComments();
        if (match(']')) {
            leaveContainer();
            return list;
        }
        while (true) {
            skipWhitespaceAndComments();
            if (match(']')) {
                // Trailing comma allowed
                break;
            }
            list.add(parseValue());
            skipWhitespaceAndComments();
            if (match(',')) {
                continue;
            }
            if (match(']')) {
                break;
            }
            throw error("Expected ',' or ']' in array");
        }
        leaveContainer();
        return list;
    }

    private String parseString() {
        char quote = advance();
        StringBuilder sb = new StringBuilder();
        while (!isEof()) {
            char ch = advance();
            if (ch == quote) {
                return sb.toString();
            }
            if (ch == '\n' || ch == '\r') {
                throw error("Unescaped newline inside string literal");
            }
            if (ch == '\\') {
                if (isEof()) {
                    throw error("Unterminated escape sequence in string");
                }
                char esc = advance();
                switch (esc) {
                    case '"', '\'', '\\', '/' -> sb.append(esc);
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'v' -> sb.append('\u000B');
                    case '0' -> {
                        if (!isEof() && isDigit(peek())) {
                            throw error("Octal escape sequences are not allowed in JSON5 strings");
                        }
                        sb.append('\0');
                    }
                    case 'x' -> sb.append((char) parseHexDigits(2));
                    case 'u' -> sb.append((char) parseHexDigits(4));
                    case '\n', '\u2028', '\u2029' -> {
                        // Line continuation: skip newline
                    }
                    case '\r' -> {
                        // Line continuation: consume optional \n in CRLF
                        if (!isEof() && peek() == '\n') {
                            advance();
                        }
                    }
                    default -> sb.append(esc);
                }
            } else {
                sb.append(ch);
            }
        }
        throw error("Unterminated string literal");
    }

    private Number parseNumber() {
        int startLine = line;
        int startCol = col;
        int sign = 1;
        boolean hasSign = false;
        if (peek() == '+' || peek() == '-') {
            sign = (advance() == '-') ? -1 : 1;
            hasSign = true;
        }
        if (isEof()) {
            throw new Json5ParseException("Expected number after sign", startLine, startCol);
        }

        // Signed Infinity / NaN
        if (peek() == 'I') {
            parseLiteral("Infinity", Double.POSITIVE_INFINITY);
            return sign < 0 ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
        }
        if (peek() == 'N') {
            parseLiteral("NaN", Double.NaN);
            return Double.NaN;
        }

        // Hexadecimal integer: 0x... or 0X...
        if (peek() == '0' && pos + 1 < length && (input.charAt(pos + 1) == 'x' || input.charAt(pos + 1) == 'X')) {
            advance(); // '0'
            advance(); // 'x'/'X'
            int hexStart = pos;
            while (!isEof() && isHexDigit(peek())) {
                advance();
            }
            if (pos == hexStart) {
                throw new Json5ParseException("Expected hexadecimal digits after 0x", startLine, startCol);
            }
            String hexDigits = input.substring(hexStart, pos);
            BigInteger bi = new BigInteger(hexDigits, 16);
            if (sign < 0) {
                bi = bi.negate();
            }
            if (bi.compareTo(BigInteger.valueOf(Long.MIN_VALUE)) >= 0
                    && bi.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) <= 0) {
                return bi.longValue();
            }
            return bi;
        }

        // Decimal number (supports leading .5 and trailing 5.)
        StringBuilder num = new StringBuilder();
        if (sign < 0) {
            num.append('-');
        }
        boolean hasIntDigits = false;
        boolean hasFracDigits = false;
        boolean isFloat = false;

        if (peek() == '0') {
            num.append(advance());
            hasIntDigits = true;
            if (!isEof() && isDigit(peek())) {
                throw new Json5ParseException("Leading zeros are not allowed in decimal numbers", startLine, startCol);
            }
        } else if (isDigit(peek())) {
            while (!isEof() && isDigit(peek())) {
                num.append(advance());
            }
            hasIntDigits = true;
        }

        if (!isEof() && peek() == '.') {
            isFloat = true;
            num.append(advance());
            while (!isEof() && isDigit(peek())) {
                num.append(advance());
                hasFracDigits = true;
            }
        }

        if (!hasIntDigits && !hasFracDigits) {
            throw new Json5ParseException("Invalid number literal", startLine, startCol);
        }

        if (!isEof() && (peek() == 'e' || peek() == 'E')) {
            isFloat = true;
            num.append(advance());
            if (!isEof() && (peek() == '+' || peek() == '-')) {
                num.append(advance());
            }
            int expStart = num.length();
            while (!isEof() && isDigit(peek())) {
                num.append(advance());
            }
            if (num.length() == expStart) {
                throw new Json5ParseException("Expected digits in exponent", startLine, startCol);
            }
        }

        String raw = num.toString();
        if (isFloat) {
            try {
                return Double.parseDouble(raw);
            } catch (NumberFormatException e) {
                throw new Json5ParseException("Invalid floating-point number: " + raw, startLine, startCol);
            }
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return new BigInteger(raw);
        }
    }

    private Object parseLiteral(String literal, Object value) {
        int startLine = line;
        int startCol = col;
        for (int i = 0; i < literal.length(); i++) {
            if (isEof() || advance() != literal.charAt(i)) {
                throw new Json5ParseException("Expected literal '" + literal + "'", startLine, startCol);
            }
        }
        if (!isEof() && isIdentifierPart(peek())) {
            throw new Json5ParseException("Unexpected identifier continuation after '" + literal + "'", startLine, startCol);
        }
        return value;
    }

    private int parseHexDigits(int count) {
        int value = 0;
        for (int i = 0; i < count; i++) {
            if (isEof()) {
                throw error("Unexpected end of input in hex escape");
            }
            char ch = advance();
            int digit = Character.digit(ch, 16);
            if (digit < 0) {
                throw error("Invalid hex digit '" + ch + "' in escape sequence");
            }
            value = (value << 4) | digit;
        }
        return value;
    }

    private void skipWhitespaceAndComments() {
        while (!isEof()) {
            char ch = peek();
            if (isJson5Whitespace(ch)) {
                advance();
            } else if (ch == '/' && pos + 1 < length) {
                char next = input.charAt(pos + 1);
                if (next == '/') {
                    advance();
                    advance();
                    while (!isEof()) {
                        char c = advance();
                        if (c == '\n' || c == '\r' || c == '\u2028' || c == '\u2029') {
                            break;
                        }
                    }
                } else if (next == '*') {
                    int commentLine = line;
                    int commentCol = col;
                    advance();
                    advance();
                    boolean closed = false;
                    while (!isEof()) {
                        char c = advance();
                        if (c == '*' && !isEof() && peek() == '/') {
                            advance();
                            closed = true;
                            break;
                        }
                    }
                    if (!closed) {
                        throw new Json5ParseException("Unterminated multi-line comment", commentLine, commentCol);
                    }
                } else {
                    break;
                }
            } else {
                break;
            }
        }
    }

    private void enterContainer() {
        depth++;
        if (depth > maxDepth) {
            throw error("Maximum nesting depth exceeded (" + maxDepth + ")");
        }
    }

    private void leaveContainer() {
        depth--;
    }

    private boolean isEof() {
        return pos >= length;
    }

    private char peek() {
        return input.charAt(pos);
    }

    private char advance() {
        char ch = input.charAt(pos++);
        if (ch == '\n') {
            line++;
            col = 1;
        } else {
            col++;
        }
        return ch;
    }

    private void consume(char expected) {
        if (isEof() || peek() != expected) {
            throw error("Expected '" + expected + "'");
        }
        advance();
    }

    private boolean match(char expected) {
        if (!isEof() && peek() == expected) {
            advance();
            return true;
        }
        return false;
    }

    private Json5ParseException error(String message) {
        return new Json5ParseException(message, line, col);
    }

    private static boolean isJson5Whitespace(char ch) {
        return ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r'
                || ch == '\u000B' || ch == '\u000C' || ch == '\u00A0'
                || ch == '\uFEFF' || ch == '\u2028' || ch == '\u2029'
                || Character.getType(ch) == Character.SPACE_SEPARATOR;
    }

    private static boolean isIdentifierStart(char ch) {
        return ch == '$' || ch == '_' || Character.isLetter(ch);
    }

    private static boolean isIdentifierPart(char ch) {
        return isIdentifierStart(ch) || Character.isDigit(ch)
                || ch == '\u200C' || ch == '\u200D'
                || Character.getType(ch) == Character.NON_SPACING_MARK
                || Character.getType(ch) == Character.COMBINING_SPACING_MARK
                || Character.getType(ch) == Character.CONNECTOR_PUNCTUATION;
    }

    private static boolean isDigit(char ch) {
        return ch >= '0' && ch <= '9';
    }

    private static boolean isHexDigit(char ch) {
        return (ch >= '0' && ch <= '9')
                || (ch >= 'a' && ch <= 'f')
                || (ch >= 'A' && ch <= 'F');
    }

    private static String typeName(Object value) {
        return value == null ? "null" : value.getClass().getSimpleName();
    }
}
