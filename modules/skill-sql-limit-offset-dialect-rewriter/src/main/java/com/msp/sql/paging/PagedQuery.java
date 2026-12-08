package com.msp.sql.paging;

import java.util.List;
import java.util.Objects;

/**
 * Result of rewriting a SQL SELECT query into a parameterized pagination query.
 *
 * @param sql        rewritten SQL with {@code ?} placeholders for limit/offset
 * @param parameters bind parameter values in the exact order required by the target dialect
 * @param dialect    target SQL dialect
 * @param limit      maximum number of rows to fetch
 * @param offset     number of rows to skip
 */
public record PagedQuery(
        String sql,
        List<Long> parameters,
        SqlDialect dialect,
        long limit,
        long offset
) {
    public PagedQuery {
        Objects.requireNonNull(sql, "sql must not be null");
        Objects.requireNonNull(parameters, "parameters must not be null");
        Objects.requireNonNull(dialect, "dialect must not be null");
        parameters = List.copyOf(parameters);
    }
}
