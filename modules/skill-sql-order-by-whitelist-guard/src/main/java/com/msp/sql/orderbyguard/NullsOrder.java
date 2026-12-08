package com.msp.sql.orderbyguard;

/**
 * SQL {@code NULLS FIRST} / {@code NULLS LAST} ordering option.
 */
public enum NullsOrder {
    DEFAULT(""),
    NULLS_FIRST(" NULLS FIRST"),
    NULLS_LAST(" NULLS LAST");

    private final String sqlSuffix;

    NullsOrder(String sqlSuffix) {
        this.sqlSuffix = sqlSuffix;
    }

    public String sqlSuffix() {
        return sqlSuffix;
    }
}
