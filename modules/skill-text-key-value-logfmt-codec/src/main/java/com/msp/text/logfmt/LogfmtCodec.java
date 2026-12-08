package com.msp.text.logfmt;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure Java 21 structured {@code logfmt} parser and serializer
 * (e.g. {@code level=info msg="hello world" latency_ms=12}).
 * Preserves key insertion order via {@link LinkedHashMap} and handles
 * quoting and escape sequences ({@code \"}, {@code \\}, {@code \n}, {@code \r}, {@code \t}).
 */
public final class LogfmtCodec {

    private LogfmtCodec() {
    }

    /**
     * Parses a single {@code logfmt} line into an insertion-ordered {@link LinkedHashMap}.
     * <ul>
     *   <li>Unquoted values: {@code level=info} -> {@code "level": "info"}</li>
     *   <li>Quoted values with escapes: {@code msg="hello \"world\"\n"} -> {@code "msg": "hello \"world\"\n"}</li>
     *   <li>Empty values: {@code err=} -> {@code "err": ""}</li>
     *   <li>Bare boolean flags: {@code debug} -> {@code "debug": "true"}</li>
     * </ul>
     */
    public static Map<String, String> parse(String line) {
        if (line == null) {
            throw new IllegalArgumentException("Logfmt line must not be null");
        }
        Map<String, String> result = new LinkedHashMap<>();
        int len = line.length();
        int i = 0;

        while (i < len) {
            // Skip whitespace
            while (i < len && isWhitespace(line.charAt(i))) {
                i++;
            }
            if (i >= len) {
                break;
            }

            // Parse key
            int keyStart = i;
            while (i < len) {
                char ch = line.charAt(i);
                if (ch == '=' || isWhitespace(ch)) {
                    break;
                }
                if (ch == '"' || ch < 0x20) {
                    throw new LogfmtParseException("Invalid character '" + ch + "' in key", i);
                }
                i++;
            }

            String key = line.substring(keyStart, i);
            if (key.isEmpty()) {
                throw new LogfmtParseException("Empty key before '='", i);
            }

            // Bare flag without '='
            if (i >= len || isWhitespace(line.charAt(i))) {
                result.put(key, "true");
                continue;
            }

            // Consume '='
            i++;
            if (i >= len || isWhitespace(line.charAt(i))) {
                result.put(key, "");
                continue;
            }

            // Parse value (quoted or unquoted)
            if (line.charAt(i) == '"') {
                int quoteStart = i;
                i++; // skip opening '"'
                StringBuilder val = new StringBuilder();
                boolean closed = false;
                while (i < len) {
                    char ch = line.charAt(i);
                    if (ch == '"') {
                        closed = true;
                        i++;
                        break;
                    }
                    if (ch == '\\') {
                        if (i + 1 >= len) {
                            throw new LogfmtParseException("Unterminated escape sequence in quoted value", i);
                        }
                        char next = line.charAt(i + 1);
                        switch (next) {
                            case '"' -> val.append('"');
                            case '\\' -> val.append('\\');
                            case 'n' -> val.append('\n');
                            case 'r' -> val.append('\r');
                            case 't' -> val.append('\t');
                            default -> throw new LogfmtParseException("Unsupported escape sequence '\\" + next + "'", i);
                        }
                        i += 2;
                    } else {
                        val.append(ch);
                        i++;
                    }
                }
                if (!closed) {
                    throw new LogfmtParseException("Unterminated quoted value", quoteStart);
                }
                if (i < len && !isWhitespace(line.charAt(i))) {
                    throw new LogfmtParseException("Unexpected character '" + line.charAt(i) + "' after closing quote", i);
                }
                result.put(key, val.toString());
            } else {
                int valStart = i;
                while (i < len && !isWhitespace(line.charAt(i))) {
                    char ch = line.charAt(i);
                    if (ch == '"' || ch == '=') {
                        throw new LogfmtParseException("Unquoted value cannot contain '" + ch + "'", i);
                    }
                    i++;
                }
                result.put(key, line.substring(valStart, i));
            }
        }
        return result;
    }

    /**
     * Serializes a map of key-value pairs into a single {@code logfmt} line,
     * preserving the map's iteration order.
     */
    public static String format(Map<String, ?> fields) {
        if (fields == null) {
            throw new IllegalArgumentException("Fields map must not be null");
        }
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, ?> entry : fields.entrySet()) {
            if (!first) {
                sb.append(' ');
            }
            appendEntry(sb, entry.getKey(), entry.getValue());
            first = false;
        }
        return sb.toString();
    }

    /**
     * Formats a single {@code key=value} entry in {@code logfmt} syntax.
     */
    public static String formatEntry(String key, Object value) {
        StringBuilder sb = new StringBuilder();
        appendEntry(sb, key, value);
        return sb.toString();
    }

    private static void appendEntry(StringBuilder sb, String key, Object value) {
        validateKey(key);
        sb.append(key).append('=');
        if (value == null) {
            return;
        }
        String str = value.toString();
        if (str.isEmpty()) {
            return;
        }
        if (needsQuoting(str)) {
            sb.append('"');
            for (int i = 0; i < str.length(); i++) {
                char ch = str.charAt(i);
                switch (ch) {
                    case '"' -> sb.append("\\\"");
                    case '\\' -> sb.append("\\\\");
                    case '\n' -> sb.append("\\n");
                    case '\r' -> sb.append("\\r");
                    case '\t' -> sb.append("\\t");
                    default -> sb.append(ch);
                }
            }
            sb.append('"');
        } else {
            sb.append(str);
        }
    }

    private static void validateKey(String key) {
        if (key == null || key.isEmpty()) {
            throw new IllegalArgumentException("Logfmt key must not be null or empty");
        }
        for (int i = 0; i < key.length(); i++) {
            char ch = key.charAt(i);
            if (isWhitespace(ch) || ch == '=' || ch == '"' || ch < 0x20) {
                throw new IllegalArgumentException("Invalid character '" + ch + "' in logfmt key: " + key);
            }
        }
    }

    private static boolean needsQuoting(String value) {
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (isWhitespace(ch) || ch == '=' || ch == '"' || ch == '\\' || ch < 0x20) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWhitespace(char ch) {
        return ch == ' ' || ch == '\t' || ch == '\r' || ch == '\n';
    }
}
