package com.msp.sys.dotenv;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 {@code .env} file parser and loader.
 *
 * <p>Supported syntax:
 * <ul>
 *   <li>Full-line comments ({@code # ...}) and inline comments after unquoted values</li>
 *   <li>Optional {@code export } prefix ({@code export KEY=VALUE})</li>
 *   <li>Single-quoted literal values ({@code '...'}) with multiline support (no escape/interpolation)</li>
 *   <li>Double-quoted values ({@code "..."}) with escapes ({@code \n}, {@code \r}, {@code \t}, {@code \"}, {@code \\}, {@code \$}),
 *       multiline support, and variable interpolation</li>
 *   <li>Variable interpolation: {@code ${VAR}}, {@code ${VAR:-default}} (fallback when unset or empty),
 *       and {@code ${VAR-default}} (fallback only when unset)</li>
 *   <li>UTF-8 BOM stripping and both LF ({@code \n}) and CRLF ({@code \r\n}) line endings</li>
 * </ul>
 */
public final class DotenvParser {

    private DotenvParser() {
    }

    /**
     * Parses {@code .env} content with an empty base environment.
     */
    public static DotenvDocument parse(String content) {
        return parse(content, Map.of());
    }

    /**
     * Parses {@code .env} content using {@code baseEnvironment} as fallback for variable interpolation.
     */
    public static DotenvDocument parse(String content, Map<String, String> baseEnvironment) {
        Objects.requireNonNull(content, "content must not be null");
        Objects.requireNonNull(baseEnvironment, "baseEnvironment must not be null");

        String normalized = stripBom(content).replace("\r\n", "\n").replace('\r', '\n');
        Map<String, String> result = new LinkedHashMap<>();

        int len = normalized.length();
        int pos = 0;
        int lineNumber = 1;

        while (pos < len) {
            // Skip horizontal whitespace at start of line
            while (pos < len && (normalized.charAt(pos) == ' ' || normalized.charAt(pos) == '\t')) {
                pos++;
            }
            if (pos >= len) {
                break;
            }

            char ch = normalized.charAt(pos);
            // Blank line
            if (ch == '\n') {
                pos++;
                lineNumber++;
                continue;
            }
            // Comment line
            if (ch == '#') {
                while (pos < len && normalized.charAt(pos) != '\n') {
                    pos++;
                }
                if (pos < len) {
                    pos++;
                    lineNumber++;
                }
                continue;
            }

            int entryStartLine = lineNumber;

            // Optional "export " prefix
            if (normalized.startsWith("export", pos)) {
                int afterExport = pos + 6;
                if (afterExport < len && (normalized.charAt(afterExport) == ' ' || normalized.charAt(afterExport) == '\t')) {
                    pos = afterExport;
                    while (pos < len && (normalized.charAt(pos) == ' ' || normalized.charAt(pos) == '\t')) {
                        pos++;
                    }
                }
            }

            // Read key up to '='
            int keyStart = pos;
            while (pos < len && normalized.charAt(pos) != '=' && normalized.charAt(pos) != '\n') {
                pos++;
            }
            if (pos >= len || normalized.charAt(pos) != '=') {
                throw new IllegalArgumentException("Malformed .env entry (missing '=') at line " + entryStartLine);
            }

            String key = normalized.substring(keyStart, pos).trim();
            validateKey(key, entryStartLine);

            pos++; // skip '='

            // Skip spaces/tabs immediately after '='
            while (pos < len && (normalized.charAt(pos) == ' ' || normalized.charAt(pos) == '\t')) {
                pos++;
            }

            String value;
            if (pos >= len || normalized.charAt(pos) == '\n') {
                value = "";
                if (pos < len) {
                    pos++;
                    lineNumber++;
                }
            } else if (normalized.charAt(pos) == '\'') {
                // Single-quoted literal (supports multiline, no escapes, no interpolation)
                pos++; // skip opening '
                StringBuilder sb = new StringBuilder();
                boolean closed = false;
                while (pos < len) {
                    char c = normalized.charAt(pos++);
                    if (c == '\n') {
                        lineNumber++;
                    }
                    if (c == '\'') {
                        closed = true;
                        break;
                    }
                    sb.append(c);
                }
                if (!closed) {
                    throw new IllegalArgumentException("Unterminated single-quoted value for key '" + key + "' at line " + entryStartLine);
                }
                pos = consumeTrailingCommentAndNewline(normalized, pos, entryStartLine);
                if (pos <= len && pos > 0 && normalized.charAt(pos - 1) == '\n') {
                    lineNumber++;
                }
                value = sb.toString();
            } else if (normalized.charAt(pos) == '"') {
                // Double-quoted (supports multiline, escapes, and interpolation)
                pos++; // skip opening "
                StringBuilder sb = new StringBuilder();
                boolean closed = false;
                while (pos < len) {
                    char c = normalized.charAt(pos++);
                    if (c == '\n') {
                        lineNumber++;
                        sb.append(c);
                    } else if (c == '\\' && pos < len) {
                        char next = normalized.charAt(pos++);
                        switch (next) {
                            case 'n' -> sb.append('\n');
                            case 'r' -> sb.append('\r');
                            case 't' -> sb.append('\t');
                            case '"' -> sb.append('"');
                            case '\\' -> sb.append('\\');
                            case '$' -> sb.append('\u0000').append('$'); // sentinel to protect escaped \$ from interpolation
                            default -> sb.append('\\').append(next);
                        }
                    } else if (c == '"') {
                        closed = true;
                        break;
                    } else {
                        sb.append(c);
                    }
                }
                if (!closed) {
                    throw new IllegalArgumentException("Unterminated double-quoted value for key '" + key + "' at line " + entryStartLine);
                }
                pos = consumeTrailingCommentAndNewline(normalized, pos, entryStartLine);
                if (pos <= len && pos > 0 && normalized.charAt(pos - 1) == '\n') {
                    lineNumber++;
                }
                value = interpolate(sb.toString(), result, baseEnvironment).replace("\u0000$", "$");
            } else {
                // Unquoted value: read until newline, stripping inline comment preceded by whitespace
                int valStart = pos;
                while (pos < len && normalized.charAt(pos) != '\n') {
                    pos++;
                }
                String raw = normalized.substring(valStart, pos);
                if (pos < len) {
                    pos++;
                    lineNumber++;
                }
                String stripped = stripInlineComment(raw).trim();
                value = interpolate(stripped, result, baseEnvironment);
            }

            result.put(key, value);
        }

        return new DotenvDocument(result);
    }

    /**
     * Reads and parses a UTF-8 {@code .env} file from disk.
     */
    public static DotenvDocument parseFile(Path path) throws IOException {
        return parseFile(path, Map.of());
    }

    /**
     * Reads and parses a UTF-8 {@code .env} file from disk with fallback {@code baseEnvironment}.
     */
    public static DotenvDocument parseFile(Path path, Map<String, String> baseEnvironment) throws IOException {
        Objects.requireNonNull(path, "path must not be null");
        String content = Files.readString(path, StandardCharsets.UTF_8);
        return parse(content, baseEnvironment);
    }

    private static int consumeTrailingCommentAndNewline(String s, int pos, int lineNumber) {
        int len = s.length();
        while (pos < len && (s.charAt(pos) == ' ' || s.charAt(pos) == '\t')) {
            pos++;
        }
        if (pos < len && s.charAt(pos) == '#') {
            while (pos < len && s.charAt(pos) != '\n') {
                pos++;
            }
        }
        if (pos < len) {
            if (s.charAt(pos) == '\n') {
                return pos + 1;
            }
            throw new IllegalArgumentException("Unexpected trailing characters after quoted value at line " + lineNumber);
        }
        return pos;
    }

    private static String stripInlineComment(String raw) {
        for (int i = 0; i < raw.length(); i++) {
            if (raw.charAt(i) == '#' && i > 0 && (raw.charAt(i - 1) == ' ' || raw.charAt(i - 1) == '\t')) {
                return raw.substring(0, i);
            }
        }
        return raw;
    }

    private static String interpolate(String input, Map<String, String> localVars, Map<String, String> baseEnv) {
        if (!input.contains("${")) {
            return input;
        }

        StringBuilder out = new StringBuilder(input.length());
        int i = 0;
        int len = input.length();

        while (i < len) {
            if (input.charAt(i) == '\u0000' && i + 1 < len && input.charAt(i + 1) == '$') {
                out.append("\u0000$");
                i += 2;
                continue;
            }
            if (input.charAt(i) == '$' && i + 1 < len && input.charAt(i + 1) == '{') {
                int close = input.indexOf('}', i + 2);
                if (close < 0) {
                    out.append(input.substring(i));
                    break;
                }
                String expr = input.substring(i + 2, close);
                out.append(evaluateExpression(expr, localVars, baseEnv));
                i = close + 1;
            } else {
                out.append(input.charAt(i));
                i++;
            }
        }

        return out.toString();
    }

    private static String evaluateExpression(String expr, Map<String, String> localVars, Map<String, String> baseEnv) {
        int colonDash = expr.indexOf(":-");
        if (colonDash >= 0) {
            String varName = expr.substring(0, colonDash).trim();
            String fallback = expr.substring(colonDash + 2);
            String resolved = lookup(varName, localVars, baseEnv);
            return (resolved == null || resolved.isEmpty()) ? fallback : resolved;
        }

        int dash = expr.indexOf('-');
        if (dash >= 0) {
            String varName = expr.substring(0, dash).trim();
            String fallback = expr.substring(dash + 1);
            String resolved = lookup(varName, localVars, baseEnv);
            return resolved == null ? fallback : resolved;
        }

        String resolved = lookup(expr.trim(), localVars, baseEnv);
        return resolved == null ? "" : resolved;
    }

    private static String lookup(String key, Map<String, String> localVars, Map<String, String> baseEnv) {
        if (localVars.containsKey(key)) {
            return localVars.get(key);
        }
        return baseEnv.get(key);
    }

    private static void validateKey(String key, int lineNumber) {
        if (key.isEmpty()) {
            throw new IllegalArgumentException("Empty key in .env at line " + lineNumber);
        }
        char first = key.charAt(0);
        if (!(Character.isLetter(first) || first == '_')) {
            throw new IllegalArgumentException("Invalid .env key '" + key + "' at line " + lineNumber);
        }
        for (int i = 1; i < key.length(); i++) {
            char c = key.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '_' || c == '.')) {
                throw new IllegalArgumentException("Invalid .env key '" + key + "' at line " + lineNumber);
            }
        }
    }

    private static String stripBom(String content) {
        if (!content.isEmpty() && content.charAt(0) == '\uFEFF') {
            return content.substring(1);
        }
        return content;
    }
}
