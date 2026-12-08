package com.msp.sql.likeescape;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Represents a safely escaped SQL {@code LIKE} bind pattern together with its escape character.
 *
 * @param pattern    escaped bind parameter value (e.g., {@code "%100\\%\\_sale%"})
 * @param escapeChar character used in the SQL {@code ESCAPE '<char>'} clause
 */
public record LikePattern(
        String pattern,
        char escapeChar
) {
    private static final Pattern SAFE_COLUMN =
            Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?$");

    public LikePattern {
        Objects.requireNonNull(pattern, "pattern must not be null");
        SqlLikeWildcardEscaper.validateEscapeChar(escapeChar);
    }

    /**
     * Returns the SQL {@code ESCAPE} clause fragment, e.g. {@code ESCAPE '\'} or {@code ESCAPE '!'}.
     */
    public String escapeClause() {
        return SqlLikeWildcardEscaper.escapeClause(escapeChar);
    }

    /**
     * Builds a parameterized SQL predicate fragment, e.g. {@code u.name LIKE ? ESCAPE '\'}.
     *
     * @param columnIdentifier validated column identifier (optionally table-qualified like {@code u.name})
     */
    public String toSqlPredicate(String columnIdentifier) {
        if (columnIdentifier == null || !SAFE_COLUMN.matcher(columnIdentifier).matches()) {
            throw new IllegalArgumentException("Invalid SQL column identifier: " + columnIdentifier);
        }
        return columnIdentifier + " LIKE ? " + escapeClause();
    }
}
