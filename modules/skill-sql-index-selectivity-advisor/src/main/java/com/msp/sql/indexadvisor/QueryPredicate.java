package com.msp.sql.indexadvisor;

import java.util.Objects;

/**
 * Represents a single WHERE clause predicate on a column.
 */
public record QueryPredicate(String column, PredicateType type) {

    public QueryPredicate {
        if (column == null || column.isBlank()) {
            throw new IllegalArgumentException("column must not be blank");
        }
        Objects.requireNonNull(type, "type must not be null");
        column = column.trim();
    }

    public static QueryPredicate eq(String column) {
        return new QueryPredicate(column, PredicateType.EQUALITY);
    }

    public static QueryPredicate inList(String column) {
        return new QueryPredicate(column, PredicateType.IN_LIST);
    }

    public static QueryPredicate range(String column) {
        return new QueryPredicate(column, PredicateType.RANGE);
    }

    public static QueryPredicate likePrefix(String column) {
        return new QueryPredicate(column, PredicateType.LIKE_PREFIX);
    }

    public static QueryPredicate likeWildcard(String column) {
        return new QueryPredicate(column, PredicateType.LIKE_WILDCARD);
    }

    public static QueryPredicate isNull(String column) {
        return new QueryPredicate(column, PredicateType.IS_NULL);
    }
}
