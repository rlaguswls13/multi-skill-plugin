package com.msp.fmt.jsondupkey;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Security-focused lexical/structural JSON scanner that detects duplicate object keys at any
 * nesting depth without building a full DOM.
 *
 * <p>Duplicate JSON keys cause parser-differential vulnerabilities across gateways, WAFs,
 * JWT verifiers, and backend parsers (first-wins vs. last-wins). This scanner unescapes
 * unicode/escape sequences in keys (so {@code "\u0061"} collides with {@code "a"}) and reports
 * exact RFC 6901 JSON Pointer paths, 1-based line/column offsets, and conflicting value snippets.
 */
public final class JsonDuplicateKeyDetector {

    private static final int MAX_SNIPPET_LENGTH = 120;
    private static final int MAX_DEPTH = 512;

    private JsonDuplicateKeyDetector() {
    }

    public static DuplicateKeyReport scan(String json) {
        Objects.requireNonNull(json, "json must not be null");
        return new Scanner(json).scanDocument();
    }

    public static DuplicateKeyReport scan(Reader reader) throws IOException {
        Objects.requireNonNull(reader, "reader must not be null");
        StringBuilder sb = new StringBuilder();
        char[] buf = new char[8192];
        int n;
        while ((n = reader.read(buf)) != -1) {
            sb.append(buf, 0, n);
        }
        return scan(sb.toString());
    }

    public static boolean hasDuplicateKeys(String json) {
        return scan(json).hasDuplicates();
    }

    /**
     * Scans the JSON document and throws {@link DuplicateKeyDetectedException} if any duplicate
     * key is detected.
     */
    public static void assertNoDuplicates(String json) {
        DuplicateKeyReport report = scan(json);
        if (report.hasDuplicates()) {
            throw new DuplicateKeyDetectedException(report);
        }
    }

    private record SeenKey(int line, int column, String valueSnippet) {
    }

    private static final class Scanner {
        private final String input;
        private final int length;
        private int pos = 0;
        private int line = 1;
        private int col = 1;

        private final List<DuplicateKeyFinding> findings = new ArrayList<>();
        private final Deque<String> pointerTokens = new ArrayDeque<>();
        private int totalObjects = 0;
        private int totalKeys = 0;

        Scanner(String input) {
            this.input = input;
            this.length = input.length();
        }

        DuplicateKeyReport scanDocument() {
            skipWhitespace();
            if (pos >= length) {
                throw new JsonScanException("Empty JSON input", line, col);
            }
            scanValue(0);
            skipWhitespace();
            if (pos < length) {
                throw new JsonScanException("Unexpected trailing character '" + input.charAt(pos) + "'", line, col);
            }
            return new DuplicateKeyReport(findings, totalObjects, totalKeys);
        }

        private String scanValue(int depth) {
            if (depth > MAX_DEPTH) {
                throw new JsonScanException("Maximum JSON nesting depth exceeded (" + MAX_DEPTH + ")", line, col);
            }
            skipWhitespace();
            if (pos >= length) {
                throw new JsonScanException("Unexpected end of JSON input", line, col);
            }
            int valueStart = pos;
            char c = input.charAt(pos);
            switch (c) {
                case '{' -> scanObject(depth + 1);
                case '[' -> scanArray(depth + 1);
                case '"' -> readString();
                case 't' -> expectLiteral("true");
                case 'f' -> expectLiteral("false");
                case 'n' -> expectLiteral("null");
                default -> {
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        scanNumber();
                    } else {
                        throw new JsonScanException("Unexpected character '" + c + "'", line, col);
                    }
                }
            }
            return extractSnippet(valueStart, pos);
        }

        private void scanObject(int depth) {
            totalObjects++;
            advance(); // '{'
            skipWhitespace();
            if (pos < length && input.charAt(pos) == '}') {
                advance();
                return;
            }

            Map<String, SeenKey> seenKeys = new LinkedHashMap<>();
            while (true) {
                skipWhitespace();
                if (pos >= length || input.charAt(pos) != '"') {
                    throw new JsonScanException("Expected object key string", line, col);
                }
                int keyLine = line;
                int keyCol = col;
                String key = readString();
                totalKeys++;

                skipWhitespace();
                if (pos >= length || input.charAt(pos) != ':') {
                    throw new JsonScanException("Expected ':' after object key", line, col);
                }
                advance(); // ':'

                pointerTokens.addLast(escapePointerToken(key));
                String valueSnippet = scanValue(depth);
                String pointer = buildPointer();
                pointerTokens.removeLast();

                SeenKey existing = seenKeys.get(key);
                if (existing != null) {
                    findings.add(new DuplicateKeyFinding(
                            pointer,
                            key,
                            existing.line(),
                            existing.column(),
                            keyLine,
                            keyCol,
                            existing.valueSnippet(),
                            valueSnippet
                    ));
                } else {
                    seenKeys.put(key, new SeenKey(keyLine, keyCol, valueSnippet));
                }

                skipWhitespace();
                if (pos >= length) {
                    throw new JsonScanException("Unterminated JSON object", line, col);
                }
                char next = input.charAt(pos);
                if (next == ',') {
                    advance();
                } else if (next == '}') {
                    advance();
                    return;
                } else {
                    throw new JsonScanException("Expected ',' or '}' in object, found '" + next + "'", line, col);
                }
            }
        }

        private void scanArray(int depth) {
            advance(); // '['
            skipWhitespace();
            if (pos < length && input.charAt(pos) == ']') {
                advance();
                return;
            }
            int index = 0;
            while (true) {
                pointerTokens.addLast(Integer.toString(index));
                scanValue(depth);
                pointerTokens.removeLast();
                index++;

                skipWhitespace();
                if (pos >= length) {
                    throw new JsonScanException("Unterminated JSON array", line, col);
                }
                char next = input.charAt(pos);
                if (next == ',') {
                    advance();
                } else if (next == ']') {
                    advance();
                    return;
                } else {
                    throw new JsonScanException("Expected ',' or ']' in array, found '" + next + "'", line, col);
                }
            }
        }

        private String readString() {
            advance(); // '"'
            StringBuilder sb = new StringBuilder();
            while (pos < length) {
                char c = advance();
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= length) {
                        throw new JsonScanException("Unterminated escape sequence in string", line, col);
                    }
                    char esc = advance();
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 > length) {
                                throw new JsonScanException("Incomplete unicode escape", line, col);
                            }
                            int codeUnit = 0;
                            for (int i = 0; i < 4; i++) {
                                char h = advance();
                                int digit = Character.digit(h, 16);
                                if (digit < 0) {
                                    throw new JsonScanException("Invalid hex digit in unicode escape: '" + h + "'", line, col);
                                }
                                codeUnit = (codeUnit << 4) | digit;
                            }
                            sb.append((char) codeUnit);
                        }
                        default -> throw new JsonScanException("Invalid escape sequence '\\" + esc + "'", line, col);
                    }
                } else if (c < 0x20) {
                    throw new JsonScanException("Unescaped control character in string", line, col);
                } else {
                    sb.append(c);
                }
            }
            throw new JsonScanException("Unterminated string literal", line, col);
        }

        private void scanNumber() {
            if (pos < length && input.charAt(pos) == '-') {
                advance();
            }
            if (pos >= length) {
                throw new JsonScanException("Invalid number", line, col);
            }
            char c = input.charAt(pos);
            if (c == '0') {
                advance();
            } else if (c >= '1' && c <= '9') {
                while (pos < length && Character.isDigit(input.charAt(pos))) {
                    advance();
                }
            } else {
                throw new JsonScanException("Invalid number syntax", line, col);
            }
            if (pos < length && input.charAt(pos) == '.') {
                advance();
                if (pos >= length || !Character.isDigit(input.charAt(pos))) {
                    throw new JsonScanException("Invalid fractional number", line, col);
                }
                while (pos < length && Character.isDigit(input.charAt(pos))) {
                    advance();
                }
            }
            if (pos < length && (input.charAt(pos) == 'e' || input.charAt(pos) == 'E')) {
                advance();
                if (pos < length && (input.charAt(pos) == '+' || input.charAt(pos) == '-')) {
                    advance();
                }
                if (pos >= length || !Character.isDigit(input.charAt(pos))) {
                    throw new JsonScanException("Invalid exponent in number", line, col);
                }
                while (pos < length && Character.isDigit(input.charAt(pos))) {
                    advance();
                }
            }
        }

        private void expectLiteral(String literal) {
            for (int i = 0; i < literal.length(); i++) {
                if (pos >= length || input.charAt(pos) != literal.charAt(i)) {
                    throw new JsonScanException("Expected literal '" + literal + "'", line, col);
                }
                advance();
            }
        }

        private void skipWhitespace() {
            while (pos < length) {
                char c = input.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    advance();
                } else {
                    break;
                }
            }
        }

        private char advance() {
            char c = input.charAt(pos++);
            if (c == '\n') {
                line++;
                col = 1;
            } else if (c == '\r') {
                if (pos < length && input.charAt(pos) == '\n') {
                    pos++;
                }
                line++;
                col = 1;
            } else {
                col++;
            }
            return c;
        }

        private String extractSnippet(int start, int end) {
            int len = end - start;
            if (len <= MAX_SNIPPET_LENGTH) {
                return input.substring(start, end);
            }
            return input.substring(start, start + MAX_SNIPPET_LENGTH - 3) + "...";
        }

        private String buildPointer() {
            StringBuilder sb = new StringBuilder();
            for (String token : pointerTokens) {
                sb.append('/').append(token);
            }
            return sb.toString();
        }

        private static String escapePointerToken(String token) {
            return token.replace("~", "~0").replace("/", "~1");
        }
    }
}
