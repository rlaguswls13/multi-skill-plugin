package com.msp.sql.nullsafe;

import java.util.Objects;

/**
 * Builds dialect-aware NULL-safe equality and inequality SQL predicates.
 */
public final class SqlNullSafePredicateBuilder {

    public enum Dialect {
        ANSI_POSTGRES,
        MYSQL,
        SQLITE,
        ORACLE_FALLBACK
    }

    private SqlNullSafePredicateBuilder() {
    }

    public static String equalsNullSafe(String leftExpr, String rightExpr, Dialect dialect) {
        Objects.requireNonNull(leftExpr, "leftExpr must not be null");
        Objects.requireNonNull(rightExpr, "rightExpr must not be null");
        Objects.requireNonNull(dialect, "dialect must not be null");
        return switch (dialect) {
            case ANSI_POSTGRES -> leftExpr + " IS NOT DISTINCT FROM " + rightExpr;
            case MYSQL -> leftExpr + " <=> " + rightExpr;
            case SQLITE -> leftExpr + " IS " + rightExpr;
            case ORACLE_FALLBACK -> "(" + leftExpr + " = " + rightExpr
                    + " OR (" + leftExpr + " IS NULL AND " + rightExpr + " IS NULL))";
        };
    }

    public static String notEqualsNullSafe(String leftExpr, String rightExpr, Dialect dialect) {
        Objects.requireNonNull(leftExpr, "leftExpr must not be null");
        Objects.requireNonNull(rightExpr, "rightExpr must not be null");
        Objects.requireNonNull(dialect, "dialect must not be null");
        return switch (dialect) {
            case ANSI_POSTGRES -> leftExpr + " IS DISTINCT FROM " + rightExpr;
            case MYSQL -> "NOT (" + leftExpr + " <=> " + rightExpr + ")";
            case SQLITE -> leftExpr + " IS NOT " + rightExpr;
            case ORACLE_FALLBACK -> "NOT (" + equalsNullSafe(leftExpr, rightExpr, Dialect.ORACLE_FALLBACK) + ")";
        };
    }
}
