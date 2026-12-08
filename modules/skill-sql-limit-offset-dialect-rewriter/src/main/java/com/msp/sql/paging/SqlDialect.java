package com.msp.sql.paging;

/**
 * Supported relational database SQL dialects for pagination rewriting.
 */
public enum SqlDialect {
    /** MySQL / MariaDB: {@code LIMIT n OFFSET m} */
    MYSQL,
    /** PostgreSQL / SQLite: {@code LIMIT n OFFSET m} */
    POSTGRES,
    /** SQL:2008 standard: {@code OFFSET m ROWS FETCH NEXT n ROWS ONLY} */
    ANSI,
    /** Oracle 12c+: {@code OFFSET m ROWS FETCH NEXT n ROWS ONLY} */
    ORACLE_12C,
    /** Microsoft SQL Server 2012+: {@code OFFSET m ROWS FETCH NEXT n ROWS ONLY} (requires top-level ORDER BY) */
    MSSQL
}
