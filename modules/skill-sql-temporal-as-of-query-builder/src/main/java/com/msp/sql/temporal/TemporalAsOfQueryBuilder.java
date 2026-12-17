package com.msp.sql.temporal;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java SQL:2011 Temporal Table query builder.
 * Supports {@code FOR SYSTEM_TIME AS OF} (ANSI/MariaDB/SQL Server) and
 * portable {@code valid_from <= ? AND (valid_to IS NULL OR valid_to > ?)} predicates.
 */
public final class TemporalAsOfQueryBuilder {

    public enum Dialect { ANSI_SYSTEM_TIME, PORTABLE_RANGE }

    public record TemporalQuery(String sql, List<Object> parameters) {}

    private TemporalAsOfQueryBuilder() {
    }

    public static TemporalQuery buildAsOf(
            String table,
            List<String> columns,
            Instant asOf,
            Dialect dialect,
            String validFromCol,
            String validToCol
    ) {
        validateIdentifier(table);
        Objects.requireNonNull(asOf, "asOf");
        Objects.requireNonNull(dialect, "dialect");
        String cols = (columns == null || columns.isEmpty()) ? "*" : String.join(", ", columns.stream().peek(TemporalAsOfQueryBuilder::validateIdentifier).toList());

        if (dialect == Dialect.ANSI_SYSTEM_TIME) {
            String sql = "SELECT " + cols + " FROM " + table + " FOR SYSTEM_TIME AS OF ?";
            return new TemporalQuery(sql, List.of(asOf));
        }
        String fromC = validFromCol == null ? "valid_from" : validFromCol;
        String toC = validToCol == null ? "valid_to" : validToCol;
        validateIdentifier(fromC);
        validateIdentifier(toC);
        String sql = "SELECT " + cols + " FROM " + table
                + " WHERE " + fromC + " <= ? AND (" + toC + " IS NULL OR " + toC + " > ?)";
        return new TemporalQuery(sql, List.of(asOf, asOf));
    }

    public static TemporalQuery buildBetween(String table, List<String> columns, Instant start, Instant end) {
        validateIdentifier(table);
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("end must not be before start");
        }
        String cols = (columns == null || columns.isEmpty()) ? "*" : String.join(", ", columns.stream().peek(TemporalAsOfQueryBuilder::validateIdentifier).toList());
        String sql = "SELECT " + cols + " FROM " + table + " FOR SYSTEM_TIME BETWEEN ? AND ?";
        return new TemporalQuery(sql, List.of(start, end));
    }

    private static void validateIdentifier(String id) {
        if (id == null || !id.matches("[a-zA-Z_][a-zA-Z0-9_]*")) {
            throw new IllegalArgumentException("Invalid SQL identifier: " + id);
        }
    }
}
