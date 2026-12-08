package com.msp.sql.paging;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Rewrites SQL {@code SELECT} (and CTE {@code WITH ... SELECT}) queries with dialect-specific
 * pagination clauses without 3rd-party SQL parser dependencies.
 *
 * <ul>
 *     <li>{@link SqlDialect#MYSQL}, {@link SqlDialect#POSTGRES}: {@code LIMIT <limit> OFFSET <offset>}</li>
 *     <li>{@link SqlDialect#ANSI}, {@link SqlDialect#ORACLE_12C}: {@code OFFSET <offset> ROWS FETCH NEXT <limit> ROWS ONLY}</li>
 *     <li>{@link SqlDialect#MSSQL}: {@code OFFSET <offset> ROWS FETCH NEXT <limit> ROWS ONLY} with top-level {@code ORDER BY} guard</li>
 * </ul>
 */
public final class SqlPaginationRewriter {

    private SqlPaginationRewriter() {
    }

    /**
     * Rewrites the given SQL query with inline numeric pagination clauses.
     * For {@link SqlDialect#MSSQL}, throws {@link IllegalArgumentException} if the query has no top-level {@code ORDER BY}.
     */
    public static String rewrite(String sql, SqlDialect dialect, long limit, long offset) {
        return rewrite(sql, dialect, limit, offset, false);
    }

    /**
     * Rewrites the given SQL query with inline numeric pagination clauses.
     *
     * @param sql              base SELECT or WITH query
     * @param dialect          target SQL dialect
     * @param limit            row limit (must be &gt;= 1)
     * @param offset           row offset (must be &gt;= 0)
     * @param mssqlAutoOrderBy if {@code true} and dialect is {@link SqlDialect#MSSQL} without a top-level {@code ORDER BY},
     *                         appends {@code ORDER BY (SELECT NULL)} before the OFFSET/FETCH clause
     * @return rewritten SQL string (trailing semicolon stripped)
     */
    public static String rewrite(String sql, SqlDialect dialect, long limit, long offset, boolean mssqlAutoOrderBy) {
        String baseSql = validateAndClean(sql, dialect, limit, offset);
        String guardedSql = applyMssqlGuard(baseSql, dialect, mssqlAutoOrderBy);

        return switch (dialect) {
            case MYSQL, POSTGRES -> guardedSql + " LIMIT " + limit + " OFFSET " + offset;
            case ANSI, ORACLE_12C, MSSQL -> guardedSql + " OFFSET " + offset + " ROWS FETCH NEXT " + limit + " ROWS ONLY";
        };
    }

    /**
     * Rewrites the given SQL query with {@code ?} bind placeholders and returns the ordered bind parameters.
     * Note that parameter order differs by dialect:
     * <ul>
     *     <li>MySQL / PostgreSQL: {@code [limit, offset]}</li>
     *     <li>ANSI / Oracle 12c+ / MSSQL: {@code [offset, limit]}</li>
     * </ul>
     */
    public static PagedQuery rewriteParameterized(String sql, SqlDialect dialect, long limit, long offset) {
        return rewriteParameterized(sql, dialect, limit, offset, false);
    }

    /**
     * Rewrites the given SQL query with {@code ?} bind placeholders and optional MSSQL auto-ORDER BY fallback.
     */
    public static PagedQuery rewriteParameterized(
            String sql,
            SqlDialect dialect,
            long limit,
            long offset,
            boolean mssqlAutoOrderBy
    ) {
        String baseSql = validateAndClean(sql, dialect, limit, offset);
        String guardedSql = applyMssqlGuard(baseSql, dialect, mssqlAutoOrderBy);

        return switch (dialect) {
            case MYSQL, POSTGRES -> new PagedQuery(
                    guardedSql + " LIMIT ? OFFSET ?",
                    List.of(limit, offset),
                    dialect,
                    limit,
                    offset
            );
            case ANSI, ORACLE_12C, MSSQL -> new PagedQuery(
                    guardedSql + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                    List.of(offset, limit),
                    dialect,
                    limit,
                    offset
            );
        };
    }

    /**
     * Checks whether the SQL query contains a top-level {@code ORDER BY} clause
     * (ignoring subqueries, window functions, string literals, and comments).
     */
    public static boolean hasTopLevelOrderBy(String sql) {
        if (sql == null || sql.isBlank()) {
            return false;
        }
        List<String> topTokens = extractTopLevelWordTokens(sql);
        for (int i = 0; i < topTokens.size() - 1; i++) {
            if ("ORDER".equals(topTokens.get(i)) && "BY".equals(topTokens.get(i + 1))) {
                return true;
            }
        }
        return false;
    }

    private static String validateAndClean(String sql, SqlDialect dialect, long limit, long offset) {
        Objects.requireNonNull(dialect, "dialect must not be null");
        if (sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("sql must not be null or blank");
        }
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be >= 1, got: " + limit);
        }
        if (offset < 0) {
            throw new IllegalArgumentException("offset must be >= 0, got: " + offset);
        }

        String trimmed = stripTrailingSemicolons(sql.trim());
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("sql must not be empty");
        }

        List<String> topTokens = extractTopLevelWordTokens(trimmed);
        if (topTokens.isEmpty()) {
            throw new IllegalArgumentException("sql contains no executable statement");
        }

        String firstKeyword = topTokens.get(0);
        if (!"SELECT".equals(firstKeyword) && !"WITH".equals(firstKeyword)) {
            throw new IllegalArgumentException("Only SELECT or WITH queries can be paginated, found: " + firstKeyword);
        }

        if (hasTopLevelPagination(topTokens)) {
            throw new IllegalArgumentException("sql already contains a top-level pagination clause (LIMIT/FETCH)");
        }

        return trimmed;
    }

    private static String applyMssqlGuard(String baseSql, SqlDialect dialect, boolean mssqlAutoOrderBy) {
        if (dialect != SqlDialect.MSSQL) {
            return baseSql;
        }
        if (hasTopLevelOrderBy(baseSql)) {
            return baseSql;
        }
        if (mssqlAutoOrderBy) {
            return baseSql + " ORDER BY (SELECT NULL)";
        }
        throw new IllegalArgumentException(
                "MSSQL OFFSET/FETCH pagination requires a top-level ORDER BY clause (or enable mssqlAutoOrderBy)");
    }

    private static boolean hasTopLevelPagination(List<String> topTokens) {
        for (int i = 0; i < topTokens.size(); i++) {
            String token = topTokens.get(i);
            if ("LIMIT".equals(token)) {
                return true;
            }
            if ("FETCH".equals(token) && i + 1 < topTokens.size()) {
                String next = topTokens.get(i + 1);
                if ("NEXT".equals(next) || "FIRST".equals(next)) {
                    return true;
                }
            }
        }
        return false;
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

    /**
     * Scans SQL and collects uppercase word tokens at parenthesis depth 0,
     * skipping string literals, quoted identifiers, and line/block comments.
     */
    private static List<String> extractTopLevelWordTokens(String sql) {
        List<String> tokens = new ArrayList<>();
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

            // Double-quoted or backtick identifier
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
                while (i < len && (Character.isLetterOrDigit(sql.charAt(i)) || sql.charAt(i) == '_')) {
                    i++;
                }
                tokens.add(sql.substring(start, i).toUpperCase(Locale.ROOT));
                continue;
            }

            i++;
        }

        return tokens;
    }
}
