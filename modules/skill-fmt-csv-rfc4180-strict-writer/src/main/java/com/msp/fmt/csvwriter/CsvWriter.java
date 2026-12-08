package com.msp.fmt.csvwriter;

import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 RFC 4180 strict CSV writer with OWASP formula-injection neutralization
 * ({@code =}, {@code +}, {@code -}, {@code @}, {@code \t}, {@code \r} prefix guard) for safe Excel exports.
 */
public final class CsvWriter {

    private CsvWriter() {
    }

    /**
     * Writes rows using {@link CsvOptions#rfc4180Safe()} (comma delimiter, {@code \r\n} CRLF,
     * formula-injection neutralization enabled).
     */
    public static String write(List<? extends List<String>> rows) {
        return write(rows, CsvOptions.rfc4180Safe());
    }

    public static String write(List<? extends List<String>> rows, CsvOptions options) {
        Objects.requireNonNull(rows, "rows must not be null");
        Objects.requireNonNull(options, "options must not be null");
        StringBuilder sb = new StringBuilder();
        for (List<String> row : rows) {
            Objects.requireNonNull(row, "row must not be null");
            appendRow(sb, row, options);
            sb.append(options.lineEnding());
        }
        return sb.toString();
    }

    public static String writeRow(List<String> fields, CsvOptions options) {
        Objects.requireNonNull(fields, "fields must not be null");
        Objects.requireNonNull(options, "options must not be null");
        StringBuilder sb = new StringBuilder();
        appendRow(sb, fields, options);
        return sb.toString();
    }

    /**
     * Neutralizes spreadsheet formula injection by prepending a single quote ({@code '})
     * when {@code value} begins with {@code =}, {@code +}, {@code -}, {@code @}, {@code \t}, or {@code \r}.
     */
    public static String neutralizeFormula(String value) {
        if (value == null || value.isEmpty()) {
            return value == null ? "" : value;
        }
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }

    private static void appendRow(StringBuilder sb, List<String> fields, CsvOptions options) {
        char delimiter = options.delimiter();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                sb.append(delimiter);
            }
            String raw = fields.get(i);
            String value = raw == null ? "" : raw;
            if (options.neutralizeFormulas()) {
                value = neutralizeFormula(value);
            }
            boolean needsQuotes = options.alwaysQuote() || requiresQuoting(value, delimiter);
            if (!needsQuotes) {
                sb.append(value);
            } else {
                sb.append('"');
                for (int j = 0; j < value.length(); j++) {
                    char c = value.charAt(j);
                    if (c == '"') {
                        sb.append("\"\"");
                    } else {
                        sb.append(c);
                    }
                }
                sb.append('"');
            }
        }
    }

    private static boolean requiresQuoting(String value, char delimiter) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == delimiter || c == '"' || c == '\r' || c == '\n') {
                return true;
            }
        }
        return false;
    }
}
