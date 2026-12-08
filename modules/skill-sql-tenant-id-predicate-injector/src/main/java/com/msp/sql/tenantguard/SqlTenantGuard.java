package com.msp.sql.tenantguard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Multi-tenant {@code tenant_id = ?} predicate injector and isolation verifier for
 * SQL {@code SELECT}, {@code UPDATE}, and {@code DELETE} statements.
 *
 * <p>Security guarantees:
 * <ul>
 *     <li>Safely injects {@code [alias.]tenant_id = ?} into {@code SELECT}, {@code UPDATE}, and {@code DELETE}</li>
 *     <li>Wraps existing top-level {@code WHERE} predicates containing top-level {@code OR} in parentheses
 *         {@code (...)} to prevent cross-tenant data leakage via operator precedence</li>
 *     <li>Computes the exact 1-based JDBC {@code ?} bind index of the injected tenant parameter</li>
 *     <li>Provides {@link #verifyTenantIsolated(String)} to reject queries lacking an unbypassable
 *         top-level tenant predicate</li>
 * </ul>
 */
public final class SqlTenantGuard {

    public static final String DEFAULT_TENANT_COLUMN = "tenant_id";

    private static final Pattern SAFE_IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");

    private static final Set<String> CLAUSE_TERMINATORS = Set.of(
            "GROUP", "HAVING", "ORDER", "LIMIT", "OFFSET", "FETCH",
            "FOR", "UNION", "INTERSECT", "EXCEPT", "RETURNING"
    );

    private SqlTenantGuard() {
    }

    /**
     * Injects {@code tenant_id = ?} into the given {@code SELECT}, {@code UPDATE}, or {@code DELETE} SQL.
     */
    public static TenantGuardedQuery inject(String sql) {
        return inject(sql, null, DEFAULT_TENANT_COLUMN);
    }

    /**
     * Injects {@code <tableAlias>.tenant_id = ?} (or {@code tenant_id = ?} if alias is null/blank).
     */
    public static TenantGuardedQuery inject(String sql, String tableAlias) {
        return inject(sql, tableAlias, DEFAULT_TENANT_COLUMN);
    }

    /**
     * Injects {@code [tableAlias.]<tenantColumn> = ?} into the given {@code SELECT}, {@code UPDATE}, or {@code DELETE} SQL.
     */
    public static TenantGuardedQuery inject(String sql, String tableAlias, String tenantColumn) {
        String cleaned = validateAndCleanSql(sql);
        String col = validateIdentifier(tenantColumn, "tenantColumn");
        String alias = (tableAlias == null || tableAlias.isBlank())
                ? null
                : validateIdentifier(tableAlias, "tableAlias");

        String qualifiedCol = (alias != null) ? (alias + "." + col) : col;
        String predicate = qualifiedCol + " = ?";

        List<TopToken> topTokens = scanTopLevelTokens(cleaned);
        if (topTokens.isEmpty()) {
            throw new IllegalArgumentException("sql contains no executable statement");
        }

        String stmtType = topTokens.get(0).upper;
        if (!"SELECT".equals(stmtType) && !"UPDATE".equals(stmtType) && !"DELETE".equals(stmtType)) {
            throw new IllegalArgumentException(
                    "Tenant guard supports only SELECT, UPDATE, and DELETE statements, found: " + stmtType);
        }

        int whereIdx = findTopLevelKeyword(topTokens, "WHERE", 0);
        int terminatorIdx = findFirstTerminator(topTokens, whereIdx == -1 ? 0 : whereIdx + 1);
        int clauseEndPos = (terminatorIdx != -1) ? topTokens.get(terminatorIdx).start : cleaned.length();

        if (whereIdx == -1) {
            String before = cleaned.substring(0, clauseEndPos).stripTrailing();
            String after = cleaned.substring(clauseEndPos).stripLeading();
            int bindIndex = countPlaceholders(before) + 1;
            String resultSql = after.isEmpty()
                    ? before + " WHERE " + predicate
                    : before + " WHERE " + predicate + " " + after;
            return new TenantGuardedQuery(resultSql, true, bindIndex, qualifiedCol);
        }

        TopToken whereToken = topTokens.get(whereIdx);
        String whereBody = cleaned.substring(whereToken.end, clauseEndPos).trim();
        if (whereBody.isEmpty()) {
            throw new IllegalArgumentException("Malformed SQL: empty WHERE clause");
        }

        // If already safely isolated at top-level AND scope, do not inject again
        if (hasSafeTenantPredicateInWhere(whereBody, col, alias)) {
            return new TenantGuardedQuery(cleaned, false, -1, qualifiedCol);
        }

        String beforeWhere = cleaned.substring(0, whereToken.end);
        String afterWhere = cleaned.substring(clauseEndPos).stripLeading();

        boolean hasTopLevelOr = hasTopLevelKeyword(whereBody, "OR");
        String prefix = beforeWhere + " " + (hasTopLevelOr ? "(" + whereBody + ")" : whereBody) + " AND ";
        int bindIndex = countPlaceholders(prefix) + 1;
        String resultSql = afterWhere.isEmpty()
                ? prefix + predicate
                : prefix + predicate + " " + afterWhere;

        return new TenantGuardedQuery(resultSql, true, bindIndex, qualifiedCol);
    }

    /**
     * Returns {@code true} if the SQL statement has an unbypassable top-level {@code tenant_id}
     * equality/IN predicate in its {@code WHERE} clause (not weakened by a top-level {@code OR}).
     */
    public static boolean hasTenantPredicate(String sql) {
        return hasTenantPredicate(sql, DEFAULT_TENANT_COLUMN);
    }

    /**
     * Returns {@code true} if the SQL statement has an unbypassable top-level predicate on {@code tenantColumn}.
     */
    public static boolean hasTenantPredicate(String sql, String tenantColumn) {
        if (sql == null || sql.isBlank()) {
            return false;
        }
        String col = validateIdentifier(tenantColumn, "tenantColumn");
        String cleaned = stripTrailingSemicolons(sql.trim());
        List<TopToken> topTokens = scanTopLevelTokens(cleaned);
        if (topTokens.isEmpty()) {
            return false;
        }
        String stmtType = topTokens.get(0).upper;
        if (!"SELECT".equals(stmtType) && !"UPDATE".equals(stmtType) && !"DELETE".equals(stmtType)) {
            return false;
        }
        int whereIdx = findTopLevelKeyword(topTokens, "WHERE", 0);
        if (whereIdx == -1) {
            return false;
        }
        int terminatorIdx = findFirstTerminator(topTokens, whereIdx + 1);
        int clauseEndPos = (terminatorIdx != -1) ? topTokens.get(terminatorIdx).start : cleaned.length();
        String whereBody = cleaned.substring(topTokens.get(whereIdx).end, clauseEndPos).trim();
        return hasSafeTenantPredicateInWhere(whereBody, col, null);
    }

    /**
     * Verifies that the SQL statement enforces top-level {@code tenant_id} isolation,
     * throwing {@link TenantIsolationException} if missing or weakened by top-level {@code OR}.
     */
    public static void verifyTenantIsolated(String sql) {
        verifyTenantIsolated(sql, DEFAULT_TENANT_COLUMN);
    }

    /**
     * Verifies that the SQL statement enforces top-level {@code tenantColumn} isolation,
     * throwing {@link TenantIsolationException} if missing or weakened by top-level {@code OR}.
     */
    public static void verifyTenantIsolated(String sql, String tenantColumn) {
        if (!hasTenantPredicate(sql, tenantColumn)) {
            throw new TenantIsolationException(
                    "SQL statement is not safely tenant-isolated on column '" + tenantColumn + "'");
        }
    }

    private static boolean hasSafeTenantPredicateInWhere(String whereBody, String col, String alias) {
        // Any top-level OR in WHERE can bypass tenant_id = ? (e.g. WHERE tenant_id = ? OR status = 'PUBLIC')
        if (hasTopLevelKeyword(whereBody, "OR")) {
            return false;
        }
        List<TopToken> tokens = scanTopLevelTokens(whereBody);
        for (int i = 0; i < tokens.size(); i++) {
            TopToken tok = tokens.get(i);
            boolean colMatches = (alias != null)
                    ? tok.raw.equalsIgnoreCase(alias + "." + col)
                    : (tok.raw.equalsIgnoreCase(col)
                            || tok.raw.toLowerCase(Locale.ROOT).endsWith("." + col.toLowerCase(Locale.ROOT)));
            if (!colMatches) {
                continue;
            }
            // Check that column is followed by '=' or 'IN' at top level
            int nextNonWs = skipWhitespace(whereBody, tok.end);
            if (nextNonWs < whereBody.length() && whereBody.charAt(nextNonWs) == '=') {
                return true;
            }
            if (i + 1 < tokens.size() && "IN".equals(tokens.get(i + 1).upper)) {
                return true;
            }
        }
        return false;
    }

    private static int skipWhitespace(String s, int from) {
        int i = from;
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static int countPlaceholders(String sqlFragment) {
        int count = 0;
        int len = sqlFragment.length();
        int i = 0;
        while (i < len) {
            char c = sqlFragment.charAt(i);
            if (c == '-' && i + 1 < len && sqlFragment.charAt(i + 1) == '-') {
                i += 2;
                while (i < len && sqlFragment.charAt(i) != '\n') {
                    i++;
                }
                continue;
            }
            if (c == '/' && i + 1 < len && sqlFragment.charAt(i + 1) == '*') {
                i += 2;
                while (i + 1 < len && !(sqlFragment.charAt(i) == '*' && sqlFragment.charAt(i + 1) == '/')) {
                    i++;
                }
                i = (i + 1 < len) ? i + 2 : len;
                continue;
            }
            if (c == '\'') {
                i++;
                while (i < len) {
                    if (sqlFragment.charAt(i) == '\'' && i + 1 < len && sqlFragment.charAt(i + 1) == '\'') {
                        i += 2;
                    } else if (sqlFragment.charAt(i) == '\'') {
                        i++;
                        break;
                    } else {
                        i++;
                    }
                }
                continue;
            }
            if (c == '"' || c == '`') {
                char q = c;
                i++;
                while (i < len && sqlFragment.charAt(i) != q) {
                    i++;
                }
                if (i < len) {
                    i++;
                }
                continue;
            }
            if (c == '?') {
                count++;
            }
            i++;
        }
        return count;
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

    private static List<TopToken> scanTopLevelTokens(String sql) {
        List<TopToken> tokens = new ArrayList<>();
        int len = sql.length();
        int depth = 0;
        int i = 0;

        while (i < len) {
            char c = sql.charAt(i);

            if (c == '-' && i + 1 < len && sql.charAt(i + 1) == '-') {
                i += 2;
                while (i < len && sql.charAt(i) != '\n') {
                    i++;
                }
                continue;
            }
            if (c == '/' && i + 1 < len && sql.charAt(i + 1) == '*') {
                i += 2;
                while (i + 1 < len && !(sql.charAt(i) == '*' && sql.charAt(i + 1) == '/')) {
                    i++;
                }
                i = (i + 1 < len) ? i + 2 : len;
                continue;
            }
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
            if (c == '"' || c == '`') {
                char q = c;
                i++;
                while (i < len && sql.charAt(i) != q) {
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
