package com.msp.sql.paraminliner;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;

/**
 * Debugging-only JDBC {@code PreparedStatement} {@code ?} parameter inliner for human-readable
 * SQL logging and slow-query diagnostics.
 *
 * <p><strong>WARNING:</strong> The output is intended strictly for logging, debugging, and
 * copy-paste diagnostics. NEVER execute inlined SQL strings against a database in place of
 * parameterized {@code PreparedStatement} execution.
 *
 * <p>Safely skips {@code ?} characters inside single-quoted string literals, quoted identifiers,
 * and SQL line/block comments.
 */
public final class SqlBindParamInliner {

    private static final HexFormat HEX = HexFormat.of();

    private SqlBindParamInliner() {
    }

    /**
     * Strictly inlines all {@code ?} placeholders in {@code sql} with the given bind parameters.
     * Throws {@link IllegalArgumentException} if placeholder count does not match parameter count.
     */
    public static String inline(String sql, Object... params) {
        List<Object> list = (params == null) ? Collections.emptyList() : Arrays.asList(params);
        return inline(sql, list);
    }

    /**
     * Strictly inlines all {@code ?} placeholders in {@code sql} with the given bind parameter list.
     * Throws {@link IllegalArgumentException} if placeholder count does not match parameter count.
     */
    public static String inline(String sql, List<?> params) {
        return inlineInternal(sql, params == null ? Collections.emptyList() : params, true);
    }

    /**
     * Leniently inlines {@code ?} placeholders up to the number of supplied parameters,
     * leaving any remaining {@code ?} placeholders untouched.
     */
    public static String inlineLenient(String sql, List<?> params) {
        return inlineInternal(sql, params == null ? Collections.emptyList() : params, false);
    }

    /**
     * Formats a single Java value into a readable SQL literal representation for debug logging.
     */
    public static String formatLiteral(Object value) {
        if (value == null) {
            return "NULL";
        }
        if (value instanceof Boolean b) {
            return b ? "TRUE" : "FALSE";
        }
        if (value instanceof BigDecimal bd) {
            return bd.toPlainString();
        }
        if (value instanceof Double d) {
            return (d.isNaN() || d.isInfinite()) ? quoteString(d.toString()) : d.toString();
        }
        if (value instanceof Float f) {
            return (f.isNaN() || f.isInfinite()) ? quoteString(f.toString()) : f.toString();
        }
        if (value instanceof Number n) {
            return n.toString();
        }
        if (value instanceof LocalDate
                || value instanceof LocalTime
                || value instanceof LocalDateTime
                || value instanceof Instant
                || value instanceof OffsetDateTime
                || value instanceof ZonedDateTime) {
            return quoteString(value.toString());
        }
        if (value instanceof Enum<?> e) {
            return quoteString(e.name());
        }
        if (value instanceof byte[] bytes) {
            return "X'" + HEX.formatHex(bytes) + "'";
        }
        return quoteString(value.toString());
    }

    private static String inlineInternal(String sql, List<?> params, boolean strict) {
        if (sql == null) {
            throw new IllegalArgumentException("sql must not be null");
        }

        StringBuilder out = new StringBuilder(sql.length() + params.size() * 12);
        int len = sql.length();
        int i = 0;
        int paramIdx = 0;
        int placeholderCount = 0;

        while (i < len) {
            char c = sql.charAt(i);

            // Line comment --
            if (c == '-' && i + 1 < len && sql.charAt(i + 1) == '-') {
                int start = i;
                i += 2;
                while (i < len && sql.charAt(i) != '\n') {
                    i++;
                }
                out.append(sql, start, i);
                continue;
            }

            // Block comment /* ... */
            if (c == '/' && i + 1 < len && sql.charAt(i + 1) == '*') {
                int start = i;
                i += 2;
                while (i + 1 < len && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/')) {
                    i++;
                }
                i = (i + 1 < len) ? i + 2 : len;
                out.append(sql, start, i);
                continue;
            }

            // Single-quoted string literal (preserve '?' inside strings!)
            if (c == '\'') {
                int start = i;
                i++;
                while (i < len) {
                    if (sql.charAt(i) == '\'' && i + 1 < len && sql.charAt(i + 1) == '\'') {
                        i += 2;
                    } else if (sql.charAt(i) == '\'') {
                        i++;
                        break;
                    } else {
                        i++;
                    }
                }
                out.append(sql, start, i);
                continue;
            }

            // Double-quoted or backtick identifier
            if (c == '"' || c == '`') {
                char quote = c;
                int start = i;
                i++;
                while (i < len) {
                    if (sql.charAt(i) == quote && i + 1 < len && sql.charAt(i + 1) == quote) {
                        i += 2;
                    } else if (sql.charAt(i) == quote) {
                        i++;
                        break;
                    } else {
                        i++;
                    }
                }
                out.append(sql, start, i);
                continue;
            }

            // Bind placeholder ?
            if (c == '?') {
                placeholderCount++;
                if (paramIdx < params.size()) {
                    out.append(formatLiteral(params.get(paramIdx++)));
                } else if (!strict) {
                    out.append('?');
                }
                i++;
                continue;
            }

            out.append(c);
            i++;
        }

        if (strict && placeholderCount != params.size()) {
            throw new IllegalArgumentException(
                    "Bind parameter count mismatch: SQL has " + placeholderCount
                            + " placeholder(s), but " + params.size() + " parameter(s) were provided");
        }

        return out.toString();
    }

    private static String quoteString(String raw) {
        return "'" + raw.replace("'", "''") + "'";
    }
}
