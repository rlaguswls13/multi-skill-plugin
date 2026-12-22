package com.msp.sql.partition;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.*;

class RangePartitionDdlPlannerTest {

    @Test
    void plansMonthlyPostgresPartitionsAndRetentionDrops() {
        var plans = RangePartitionDdlPlanner.planMonthly(
                "events", YearMonth.of(2026, 1), 3, RangePartitionDdlPlanner.Dialect.POSTGRESQL);
        assertEquals(3, plans.size());
        assertEquals("events_p202601", plans.get(0).partitionName());
        assertTrue(plans.get(0).createDdl().contains("FOR VALUES FROM ('2026-01-01') TO ('2026-02-01')"));

        var expired = RangePartitionDdlPlanner.expiredPartitions(plans, LocalDate.of(2026, 3, 1));
        assertEquals(2, expired.size());
        assertEquals("DROP TABLE IF EXISTS events_p202601;", expired.get(0).dropDdl());
    }

    @Test
    void plansDailyMysqlPartitions() {
        var plans = RangePartitionDdlPlanner.planDaily(
                "audit_log", LocalDate.of(2026, 5, 10), 2, RangePartitionDdlPlanner.Dialect.MYSQL);
        assertEquals(2, plans.size());
        assertTrue(plans.get(0).createDdl().contains("ADD PARTITION (PARTITION audit_log_p20260510 VALUES LESS THAN (TO_DAYS('2026-05-11')))"));
    }

    @Test
    void rejectsInvalidTableOrNonPositiveCount() {
        assertThrows(IllegalArgumentException.class,
                () -> RangePartitionDdlPlanner.planMonthly("bad-name", YearMonth.of(2026, 1), 1, RangePartitionDdlPlanner.Dialect.POSTGRESQL));
        assertThrows(IllegalArgumentException.class,
                () -> RangePartitionDdlPlanner.planDaily("logs", LocalDate.of(2026, 1, 1), 0, RangePartitionDdlPlanner.Dialect.POSTGRESQL));
    }
}
