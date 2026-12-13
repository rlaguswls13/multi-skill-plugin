package com.msp.sql.indexadvisor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Access pattern of a SQL query against a single target table.
 */
public final class QueryPattern {

    private final String tableName;
    private final List<QueryPredicate> wherePredicates;
    private final List<String> joinColumns;
    private final List<String> orderByColumns;
    private final List<String> groupByColumns;
    private final List<String> selectColumns;

    public QueryPattern(
            String tableName,
            List<QueryPredicate> wherePredicates,
            List<String> joinColumns,
            List<String> orderByColumns,
            List<String> groupByColumns,
            List<String> selectColumns
    ) {
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalArgumentException("tableName must not be blank");
        }
        this.tableName = tableName.trim();
        this.wherePredicates = wherePredicates == null ? List.of() : List.copyOf(wherePredicates);
        this.joinColumns = joinColumns == null ? List.of() : List.copyOf(joinColumns);
        this.orderByColumns = orderByColumns == null ? List.of() : List.copyOf(orderByColumns);
        this.groupByColumns = groupByColumns == null ? List.of() : List.copyOf(groupByColumns);
        this.selectColumns = selectColumns == null ? List.of() : List.copyOf(selectColumns);
    }

    public static Builder forTable(String tableName) {
        return new Builder(tableName);
    }

    public String tableName() {
        return tableName;
    }

    public List<QueryPredicate> wherePredicates() {
        return wherePredicates;
    }

    public List<String> joinColumns() {
        return joinColumns;
    }

    public List<String> orderByColumns() {
        return orderByColumns;
    }

    public List<String> groupByColumns() {
        return groupByColumns;
    }

    public List<String> selectColumns() {
        return selectColumns;
    }

    public static final class Builder {
        private final String tableName;
        private final List<QueryPredicate> wherePredicates = new ArrayList<>();
        private final List<String> joinColumns = new ArrayList<>();
        private final List<String> orderByColumns = new ArrayList<>();
        private final List<String> groupByColumns = new ArrayList<>();
        private final List<String> selectColumns = new ArrayList<>();

        private Builder(String tableName) {
            if (tableName == null || tableName.isBlank()) {
                throw new IllegalArgumentException("tableName must not be blank");
            }
            this.tableName = tableName.trim();
        }

        public Builder where(QueryPredicate predicate) {
            this.wherePredicates.add(Objects.requireNonNull(predicate, "predicate must not be null"));
            return this;
        }

        public Builder whereEq(String column) {
            return where(QueryPredicate.eq(column));
        }

        public Builder whereIn(String column) {
            return where(QueryPredicate.inList(column));
        }

        public Builder whereRange(String column) {
            return where(QueryPredicate.range(column));
        }

        public Builder whereLikePrefix(String column) {
            return where(QueryPredicate.likePrefix(column));
        }

        public Builder whereLikeWildcard(String column) {
            return where(QueryPredicate.likeWildcard(column));
        }

        public Builder joinOn(String... columns) {
            for (String c : columns) {
                if (c != null && !c.isBlank()) {
                    this.joinColumns.add(c.trim());
                }
            }
            return this;
        }

        public Builder orderBy(String... columns) {
            for (String c : columns) {
                if (c != null && !c.isBlank()) {
                    this.orderByColumns.add(c.trim());
                }
            }
            return this;
        }

        public Builder groupBy(String... columns) {
            for (String c : columns) {
                if (c != null && !c.isBlank()) {
                    this.groupByColumns.add(c.trim());
                }
            }
            return this;
        }

        public Builder select(String... columns) {
            for (String c : columns) {
                if (c != null && !c.isBlank()) {
                    this.selectColumns.add(c.trim());
                }
            }
            return this;
        }

        public QueryPattern build() {
            return new QueryPattern(
                    tableName,
                    wherePredicates,
                    joinColumns,
                    orderByColumns,
                    groupByColumns,
                    selectColumns
            );
        }
    }
}
