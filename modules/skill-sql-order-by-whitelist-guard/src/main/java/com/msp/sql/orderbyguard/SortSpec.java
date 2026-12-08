package com.msp.sql.orderbyguard;

import java.util.Objects;

/**
 * A single sort specification referencing a logical field name, direction, and null ordering.
 *
 * @param field      logical field key validated against an {@link OrderByWhitelistGuard}
 * @param direction  sort direction ({@link SortDirection#ASC} or {@link SortDirection#DESC})
 * @param nullsOrder null placement ({@link NullsOrder#DEFAULT}, {@link NullsOrder#NULLS_FIRST}, or {@link NullsOrder#NULLS_LAST})
 */
public record SortSpec(
        String field,
        SortDirection direction,
        NullsOrder nullsOrder
) {
    public SortSpec {
        if (field == null || field.isBlank()) {
            throw new IllegalArgumentException("field must not be null or blank");
        }
        Objects.requireNonNull(direction, "direction must not be null");
        Objects.requireNonNull(nullsOrder, "nullsOrder must not be null");
    }

    public static SortSpec asc(String field) {
        return new SortSpec(field, SortDirection.ASC, NullsOrder.DEFAULT);
    }

    public static SortSpec desc(String field) {
        return new SortSpec(field, SortDirection.DESC, NullsOrder.DEFAULT);
    }

    public static SortSpec of(String field, SortDirection direction, NullsOrder nullsOrder) {
        return new SortSpec(field, direction, nullsOrder);
    }
}
