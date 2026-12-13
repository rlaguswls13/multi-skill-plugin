package com.msp.dsl.sqltpl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Parameterized SQL statement with {@code ?} placeholders and ordered bind parameter values.
 */
public record BoundSql(String sql, List<Object> parameters) {

    public BoundSql {
        Objects.requireNonNull(sql, "sql must not be null");
        parameters = parameters == null
                ? List.of()
                : Collections.unmodifiableList(new ArrayList<>(parameters));
    }
}
