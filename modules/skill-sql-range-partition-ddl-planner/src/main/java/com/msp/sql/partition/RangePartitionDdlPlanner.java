package com.msp.sql.partition;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Generates monthly or daily SQL {@code RANGE} partition creation and retention drop DDL
 * statements for PostgreSQL and MySQL partitioned tables.
 */
public final class RangePartitionDdlPlanner {

    public enum Dialect { POSTGRESQL, MYSQL }

    public record PartitionPlan(String partitionName, LocalDate fromInclusive, LocalDate toExclusive, String createDdl, String dropDdl) {}

    private static final DateTimeFormatter YM_FMT = DateTimeFormatter.ofPattern("yyyyMM");
    private static final DateTimeFormatter YMD_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private RangePartitionDdlPlanner() {}

    public static List<PartitionPlan> planMonthly(String tableName, YearMonth startMonth, int months, Dialect dialect) {
        validateIdentifier(tableName);
        Objects.requireNonNull(startMonth, "startMonth cannot be null");
        Objects.requireNonNull(dialect, "dialect cannot be null");
        if (months <= 0) {
            throw new IllegalArgumentException("months must be positive");
        }
        List<PartitionPlan> plans = new ArrayList<>(months);
        for (int i = 0; i < months; i++) {
            YearMonth ym = startMonth.plusMonths(i);
            LocalDate from = ym.atDay(1);
            LocalDate to = ym.plusMonths(1).atDay(1);
            String partName = tableName + "_p" + ym.format(YM_FMT);
            plans.add(buildPlan(tableName, partName, from, to, dialect));
        }
        return List.copyOf(plans);
    }

    public static List<PartitionPlan> planDaily(String tableName, LocalDate startDate, int days, Dialect dialect) {
        validateIdentifier(tableName);
        Objects.requireNonNull(startDate, "startDate cannot be null");
        Objects.requireNonNull(dialect, "dialect cannot be null");
        if (days <= 0) {
            throw new IllegalArgumentException("days must be positive");
        }
        List<PartitionPlan> plans = new ArrayList<>(days);
        for (int i = 0; i < days; i++) {
            LocalDate from = startDate.plusDays(i);
            LocalDate to = from.plusDays(1);
            String partName = tableName + "_p" + from.format(YMD_FMT);
            plans.add(buildPlan(tableName, partName, from, to, dialect));
        }
        return List.copyOf(plans);
    }

    public static List<PartitionPlan> expiredPartitions(List<PartitionPlan> allPlans, LocalDate retentionCutoff) {
        Objects.requireNonNull(allPlans, "allPlans cannot be null");
        Objects.requireNonNull(retentionCutoff, "retentionCutoff cannot be null");
        return allPlans.stream()
                .filter(p -> !p.toExclusive().isAfter(retentionCutoff))
                .toList();
    }

    private static PartitionPlan buildPlan(String table, String partName, LocalDate from, LocalDate to, Dialect dialect) {
        String createDdl;
        String dropDdl;
        if (dialect == Dialect.POSTGRESQL) {
            createDdl = "CREATE TABLE IF NOT EXISTS " + partName + " PARTITION OF " + table
                    + " FOR VALUES FROM ('" + from + "') TO ('" + to + "');";
            dropDdl = "DROP TABLE IF EXISTS " + partName + ";";
        } else {
            createDdl = "ALTER TABLE " + table + " ADD PARTITION (PARTITION " + partName
                    + " VALUES LESS THAN (TO_DAYS('" + to + "')));";
            dropDdl = "ALTER TABLE " + table + " DROP PARTITION " + partName + ";";
        }
        return new PartitionPlan(partName, from, to, createDdl, dropDdl);
    }

    private static void validateIdentifier(String id) {
        if (id == null || !id.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException("Invalid table identifier: " + id);
        }
    }
}
