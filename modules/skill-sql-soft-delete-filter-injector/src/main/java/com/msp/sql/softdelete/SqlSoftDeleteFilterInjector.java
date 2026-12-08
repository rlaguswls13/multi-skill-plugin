package com.msp.sql.softdelete;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Safely injects a soft-delete filter predicate (default {@code deleted_at IS NULL}) into
 * SQL {@code SELECT} and {@code UPDATE} statements without 3rd-party parser dependencies.
 *
 * <p>Key safety guarantees:
 * <ul>
 *     <li>Inserts {@code WHERE <predicate>} before {@code GROUP BY}, {@code HAVING}, {@code ORDER BY},
 *         {@code LIMIT}, {@code OFFSET}, {@code FETCH}, {@code FOR}, {@code UNION}, or {@code RETURNING}</li>
 *     <li>When an existing top-level {@code WHERE} contains a top-level {@code OR}, wraps the original
 *         condition in parentheses {@code (...)} before appending {@code AND <predicate>} to prevent
 *         operator-precedence soft-delete leaks</li>
 *     <li>Idempotent when the top-level {@code WHERE} already enforces {@code <col> IS NULL}</li>
 *     <li>Ignores clauses inside subqueries, string literals, quoted identifiers, and comments</li>
 * </ul>
 */
public final class SqlSoftDeleteFilterInjector {

    public static final String DEFAULT_DELETED_AT_COLUMN = "deleted_at";

    private static final Pattern SAFE_IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");

    private static final Set<String> CLAUSE_TERMINATORS = Set.of(
            "GROUP", "HAVING", "ORDER", "LIMIT", "OFFSET", "FETCH",
            "FOR", "UNION", "INTERSECT", "EXCEPT", "RETURNING"
    );

    private SqlSoftDeleteFilterInjector() {
    }

    /**
     * Injects {@code deleted_at IS NULL} into the given {@code SELECT} or {@code UPDATE} SQL.
     */
    public static String inject(String sql) {
        return inject(sql, null, DEFAULT_DELETED_AT_COLUMN);
    }

    /**
     * Injects {@code <tableAlias>.deleted_at IS NULL} (or {@code deleted_at IS NULL} if alias is null/blank).
     */
    public static String inject(String sql, String tableAlias) {
        return inject(sql, tableAlias, DEFAULT_DELETED_AT_COLUMN);
    }

    /**
     * Injects {@code [tableAlias.]<deletedAtColumn> IS NULL} into the given {@code SELECT} or {@code UPDATE} SQL.
     */
    public static String inject(String sql, String tableAlias, String deletedAtColumn) {
        String cleaned = validateAndCleanSql(sql);
        String col = validateIdentifier(deletedAtColumn, "deletedAtColumn");
        String alias = (tableAlias == null || tableAlias.isBlank())
                ? null
                : validateIdentifier(tableAlias, "tableAlias");

        String qualifiedCol = (alias != null) ? (alias + "." + col) : col;
        String predicate = qualifiedCol + " IS NULL";

        List<TopToken> topTokens = scanTopLevelTokens(cleaned);
        if (topTokens.isEmpty()) {
            throw new IllegalArgumentException("sql contains no executable statement");
        }

        String stmtType = topTokens.get(0).upper;
        if (!"SELECT".equals(stmtType) && !"UPDATE".equals(stmtType)) {
            throw new IllegalArgumentException(
                    "Soft-delete injection supports only SELECT and UPDATE statements, found: " + stmtType);
        }

        int whereIdx = findTopLevelKeyword(topTokens, "WHERE", 0);
        int terminatorIdx = findFirstTerminator(topTokens, whereIdx == -1 ? 0 : whereIdx + 1);
        int clauseEndPos = (terminatorIdx != -1) ? topTokens.get(terminatorIdx).start : cleaned.length();

        if (whereIdx == -1) {
            String before = cleaned.substring(0, clauseEndPos).stripTrailing();
            String after = cleaned.substring(clauseEndPos).stripLeading();
            if (after.isEmpty()) {
                return before + " WHERE " + predicate;
            }
            return before + " WHERE " + predicate + " " + after;
        }

        // Existing top-level WHERE found
        TopToken whereToken = topTokens.get(whereIdx);
        String whereBody = cleaned.substring(whereToken.end, clauseEndPos).trim();
        if (whereBody.isEmpty()) {
            throw new IllegalArgumentException("Malformed SQL: empty WHERE clause");
        }

        // Idempotency check: if top-level WHERE already has `<col> IS NULL` (not weakened by top-level OR)
        if (containsActiveSoftDeletePredicate(whereBody, col, alias)) {
            return cleaned;
        }

        String beforeWhere = cleaned.substring(0, whereToken.end);
        String afterWhere = cleaned.substring(clauseEndPos).stripLeading();

        boolean hasTopLevelOr = hasTopLevelKeyword(whereBody, "OR");
        String newWhereBody = hasTopLevelOr
                ? "(" + whereBody + ") AND " + predicate
                : whereBody + " AND " + predicate;

        if (afterWhere.isEmpty()) {
            return beforeWhere + " " + newWhereBody;
        }
        return beforeWhere + " " + newWhereBody + " " + afterWhere;
    }

    /**
     * Checks whether the given SQL already has a top-level soft-delete {@code IS NULL} filter
     * on {@code deletedAtColumn} that is not weakened by a top-level {@code OR}.
     */
    public static boolean hasSoftDeleteFilter(String sql, String deletedAtColumn) {
        if (sql == null || sql.isBlank()) {
            return false;
        }
        String col = validateIdentifier(deletedAtColumn, "deletedAtColumn");
        String cleaned = stripTrailingSemicolons(sql.trim());
        List<TopToken> topTokens = scanTopLevelTokens(cleaned);
        int whereIdx = findTopLevelKeyword(topTokens, "WHERE", 0);
        if (whereIdx == -1) {
            return false;
        }
        int terminatorIdx = findFirstTerminator(topTokens, whereIdx + 1);
        int clauseEndPos = (terminatorIdx != -1) ? topTokens.get(terminatorIdx).start : cleaned.length();
        String whereBody = cleaned.substring(topTokens.get(whereIdx).end, clauseEndPos).trim();
        return containsActiveSoftDeletePredicate(whereBody, col, null);
    }

    private static boolean containsActiveSoftDeletePredicate(String whereBody, String col, String alias) {
        if (hasTopLevelKeyword(whereBody, "OR")) {
            return false;
        }
        List<TopToken> tokens = scanTopLevelTokens(whereBody);
        for (int i = 0; i <= tokens.size() - 3; i++) {
            TopToken t0 = tokens.get(i);
            TopToken t1 = tokens.get(i + 1);
            TopToken t2 = tokens.get(i + 2);
            if ("IS".equals(t1.upper) && "NULL".equals(t2.upper)) {
                String target = t0.raw;
                if (alias != null) {
                    if (target.equalsIgnoreCase(alias + "." + col)) {
                        return true;
                    }
                } else {
                    if (target.equalsIgnoreCase(col) || target.toLowerCase(Locale.ROOT).endsWith("." + col.toLowerCase(Locale.ROOT))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean hasTopLevelKeyword(String fragment, String keyword) {
        for (TopToken t : scanTopLevelTokens(fragment)) {
            if (keyword.equals(t.upper)) {
                return true;
            }
        }
        return false;
    }

    private static int findTopLevelKeyword(List<TopToken> tokens, String keyword, int fromIdx) {
        for (int i = fromIdx; i < tokens.size(); i++) {
            if (keyword.equals(tokens.get(i).upper)) {
                return i;
            }
        }
        return -1;
    }

    private static int findFirstTerminator(List<TopToken> tokens, int fromIdx) {
        for (int i = fromIdx; i < tokens.size(); i++) {
            if (CLAUSE_TERMINATORS.contains(tokens.get(i).upper)) {
                return i;
            }
        }
        return -1;
    }

    private static String validateAndCleanSql(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("sql must not be null or blank");
        }
        String cleaned = stripTrailingSemicolons(sql.trim());
        if (cleaned.isEmpty()) {
            throw new IllegalArgumentException("sql must not be empty");
        }
        return cleaned;
    }

    private static String stripTrailingSemicolons(String sql) {
        int end = sql.length();
        while (end > 0) {
            char c = sql.charAt(end - 1);
            if (c == ';' || Character.isWhitespace(c)) {
                end--;
            } else {
                break;
            }
        }
        return sql.substring(0, end);
    }

    private static String validateIdentifier(String identifier, String label) {
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException(label + " must not be null or blank");
        }
        String trimmed = identifier.trim();
        if (!SAFE_IDENTIFIER.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Invalid SQL identifier for " + label + ": " + identifier);
        }
        return trimmed;
    }

    private record TopToken(String raw, String upper, int start, int end) {
    }

    /**
     * Extracts word/qualified-identifier tokens at parenthesis depth 0, skipping
     * string literals, quoted identifiers, and line/block comments.
     */
    private static List<TopToken> scanTopLevelTokens(String sql) {
        List<TopToken> tokens = new ArrayList<>();
        int len = sql.length();
        int depth = 0;
        int i = 0;

        while (i < len) {
            char c = sql.charAt(i);

            // Line comment --
            if (c == '-' && i + 1 < len && sql.charAt(i + 1) == '-') {
                i += 2;
                while (i < len && sql.charAt(i) != '\n') {
                    i++;
                }
                continue;
            }

            // Block comment /* ... */
            if (c == '/' && i + 1 < len && sql.charAt(i + 1) == '*') {
                i += 2;
                while (i + 1 < len && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/')) {
                    i++;
                }
                i = (i + 1 < len) ? i + 2 : len;
                continue;
            }

            // Single-quoted string literal
            if (c == '\'') {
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
                continue;
            }

            // Quoted identifiers
            if (c == '"' || c == '`') {
                char quote = c;
                i++;
                while (i < len && sql.charAt(i) != quote) {
                    i++;
                }
                if (i < len) {
                    i++;
                }
                continue;
            }

            if (c == '(') {
                depth++;
                i++;
                continue;
            }
            if (c == ')') {
                depth = Math.max(0, depth - 1);
                i++;
                continue;
            }

            if (depth == 0 && (Character.isLetter(c) || c == '_')) {
                int start = i;
                while (i < len && (Character.isLetterOrDigit(sql.charAt(i)) || sql.charAt(i) == '_' || sql.charAt(i) == '.')) {
                    i++;
                }
                String raw = sql.substring(start, i);
                tokens.add(new TopToken(raw, raw.toUpperCase(Locale.ROOT), start, i));
                continue;
            }

            i++;
        }

        return tokens;
    }
}
