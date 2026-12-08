package com.msp.sql.fingerprint;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Normalizes raw SQL statements into canonical fingerprints for slow-query aggregation,
 * APM grouping, and query plan caching.
 *
 * <p>Normalization rules:
 * <ol>
 *     <li>Strips {@code --}, {@code #}, and {@code /* ... *&#47;} comments (preserving comment-like text inside string literals).</li>
 *     <li>Replaces single-quoted string literals and numeric/hex literals with {@code ?}.</li>
 *     <li>Lowercases unquoted SQL keywords and identifiers while preserving quoted identifiers.</li>
 *     <li>Collapses runs of whitespace into a single space and strips trailing semicolons.</li>
 *     <li>Folds {@code in (?, ?, ...)} lists into {@code in (?+)}.</li>
 * </ol>
 */
public final class SqlFingerprintNormalizer {

    private static final Pattern IN_LIST_PATTERN =
            Pattern.compile("\\bin\\s*\\(\\s*\\?(?:\\s*,\\s*\\?)*\\s*\\)");

    private SqlFingerprintNormalizer() {
    }

    /**
     * Normalizes a SQL statement into its canonical fingerprint string.
     */
    public static String normalize(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("sql must not be null or blank");
        }

        StringBuilder out = new StringBuilder(sql.length());
        int len = sql.length();
        int i = 0;

        while (i < len) {
            char c = sql.charAt(i);

            // 1. Line comments: -- ... or # ...
            if ((c == '-' && i + 1 < len && sql.charAt(i + 1) == '-') || c == '#') {
                i += (c == '-') ? 2 : 1;
                while (i < len && sql.charAt(i) != '\n') {
                    i++;
                }
                appendSpaceIfNeeded(out);
                continue;
            }

            // 2. Block comment: /* ... */
            if (c == '/' && i + 1 < len && sql.charAt(i + 1) == '*') {
                i += 2;
                while (i + 1 < len && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/')) {
                    i++;
                }
                i = (i + 1 < len) ? i + 2 : len;
                appendSpaceIfNeeded(out);
                continue;
            }

            // 3. Single-quoted string literal -> ?
            if (c == '\'') {
                i++;
                while (i < len) {
                    char sc = sql.charAt(i);
                    if (sc == '\\' && i + 1 < len) {
                        i += 2;
                    } else if (sc == '\'' && i + 1 < len && sql.charAt(i + 1) == '\'') {
                        i += 2;
                    } else if (sc == '\'') {
                        i++;
                        break;
                    } else {
                        i++;
                    }
                }
                out.append('?');
                continue;
            }

            // 4. Double-quoted or backtick identifier -> preserve as-is
            if (c == '"' || c == '`') {
                char quote = c;
                out.append(quote);
                i++;
                while (i < len) {
                    char qc = sql.charAt(i);
                    out.append(qc);
                    i++;
                    if (qc == quote) {
                        if (i < len && sql.charAt(i) == quote) {
                            out.append(quote);
                            i++;
                        } else {
                            break;
                        }
                    }
                }
                continue;
            }

            // 5. Whitespace collapse
            if (Character.isWhitespace(c)) {
                while (i < len && Character.isWhitespace(sql.charAt(i))) {
                    i++;
                }
                appendSpaceIfNeeded(out);
                continue;
            }

            // 6. Hex literal: 0x[0-9a-fA-F]+ (not part of identifier)
            if (c == '0' && i + 2 < len
                    && (sql.charAt(i + 1) == 'x' || sql.charAt(i + 1) == 'X')
                    && isHexDigit(sql.charAt(i + 2))
                    && !isPrecededByIdentifierChar(out)) {
                i += 2;
                while (i < len && isHexDigit(sql.charAt(i))) {
                    i++;
                }
                out.append('?');
                continue;
            }

            // 7. Signed numeric literal in value position (e.g., = -42, (-3.14), , -5)
            if ((c == '-' || c == '+') && i + 1 < len && Character.isDigit(sql.charAt(i + 1))
                    && isUnarySignContext(out)) {
                i++;
                i = consumeNumber(sql, i);
                out.append('?');
                continue;
            }

            // 8. Unsigned numeric literal (not part of identifier like col1 or user_2)
            if (Character.isDigit(c) && !isPrecededByIdentifierChar(out)) {
                i = consumeNumber(sql, i);
                out.append('?');
                continue;
            }

            // 9. Regular character: lowercase unquoted SQL text
            out.append(Character.toLowerCase(c));
            i++;
        }

        String normalized = stripTrailingSemicolonsAndWhitespace(out.toString().trim());
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("sql contains only comments or whitespace");
        }

        // Fold IN (?, ?, ...) -> in (?+)
        normalized = IN_LIST_PATTERN.matcher(normalized).replaceAll("in (?+)");
        return normalized;
    }

    /**
     * Normalizes the SQL statement and computes its deterministic SHA-256 fingerprint ID.
     */
    public static SqlFingerprint fingerprint(String sql) {
        String normalized = normalize(sql);
        return new SqlFingerprint(normalized, sha256Hex(normalized));
    }

    private static int consumeNumber(String sql, int start) {
        int len = sql.length();
        int i = start;
        while (i < len && Character.isDigit(sql.charAt(i))) {
            i++;
        }
        if (i < len && sql.charAt(i) == '.' && i + 1 < len && Character.isDigit(sql.charAt(i + 1))) {
            i++;
            while (i < len && Character.isDigit(sql.charAt(i))) {
                i++;
            }
        }
        if (i < len && (sql.charAt(i) == 'e' || sql.charAt(i) == 'E')) {
            int expIdx = i + 1;
            if (expIdx < len && (sql.charAt(expIdx) == '+' || sql.charAt(expIdx) == '-')) {
                expIdx++;
            }
            if (expIdx < len && Character.isDigit(sql.charAt(expIdx))) {
                i = expIdx;
                while (i < len && Character.isDigit(sql.charAt(i))) {
                    i++;
                }
            }
        }
        return i;
    }

    private static boolean isPrecededByIdentifierChar(StringBuilder out) {
        if (out.isEmpty()) {
            return false;
        }
        char prev = out.charAt(out.length() - 1);
        return Character.isLetterOrDigit(prev) || prev == '_' || prev == '$';
    }

    private static boolean isUnarySignContext(StringBuilder out) {
        int idx = out.length() - 1;
        while (idx >= 0 && out.charAt(idx) == ' ') {
            idx--;
        }
        if (idx < 0) {
            return true;
        }
        char prev = out.charAt(idx);
        return prev == '=' || prev == '(' || prev == ',' || prev == '<' || prev == '>'
                || prev == '!' || prev == '+' || prev == '-' || prev == '*' || prev == '/';
    }

    private static boolean isHexDigit(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    private static void appendSpaceIfNeeded(StringBuilder out) {
        if (!out.isEmpty() && out.charAt(out.length() - 1) != ' ') {
            out.append(' ');
        }
    }

    private static String stripTrailingSemicolonsAndWhitespace(String s) {
        int end = s.length();
        while (end > 0) {
            char c = s.charAt(end - 1);
            if (c == ';' || Character.isWhitespace(c)) {
                end--;
            } else {
                break;
            }
        }
        return s.substring(0, end);
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
