package com.msp.sql.explain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SqlExplainPlanAnalyzerTest {

    @Test
    void detectsPostgresSeqScanHighCostDiskSortAndRowDrift() {
        String pgPlan = """
                Sort  (cost=18420.50..18670.50 rows=100000 width=64) (actual time=210.45..245.10 rows=98000 loops=1)
                  Sort Key: created_at DESC
                  Sort Method: external merge  Disk: 12400kB
                  ->  Seq Scan on orders  (cost=0.00..4520.00 rows=500 width=64) (actual time=0.05..95.20 rows=98000 loops=1)
                        Filter: (status = 'PAID'::text)
                """;

        ExplainAnalysisReport report = SqlExplainPlanAnalyzer.analyze(pgPlan);

        assertEquals(PlanDialect.POSTGRES, report.detectedDialect());
        assertEquals(2, report.nodes().size());
        assertTrue(report.hasCriticalFindings());
        assertTrue(report.hasFinding(FindingCode.FULL_TABLE_SCAN));
        assertTrue(report.hasFinding(FindingCode.EXTERNAL_SORT_SPILL));
        assertTrue(report.hasFinding(FindingCode.HIGH_COST));
        assertTrue(report.hasFinding(FindingCode.ROW_ESTIMATE_DRIFT));
        assertEquals(18670.50, report.maxCost(), 0.01);
        assertEquals(100000L, report.maxEstimatedRows());
    }

    @Test
    void detectsMysqlTabularFullScanFilesortAndTemporaryTable() {
        String mysqlPlan = """
                +----+-------------+--------+------------+------+---------------+------+---------+------+-------+----------+---------------------------------+
                | id | select_type | table  | partitions | type | possible_keys | key  | key_len | ref  | rows  | filtered | Extra                           |
                +----+-------------+--------+------------+------+---------------+------+---------+------+-------+----------+---------------------------------+
                |  1 | SIMPLE      | orders | NULL       | ALL  | NULL          | NULL | NULL    | NULL | 85000 |    10.00 | Using where; Using temporary; Using filesort |
                +----+-------------+--------+------------+------+---------------+------+---------+------+-------+----------+---------------------------------+
                """;

        ExplainAnalysisReport report = SqlExplainPlanAnalyzer.analyze(mysqlPlan);

        assertEquals(PlanDialect.MYSQL, report.detectedDialect());
        assertEquals(1, report.nodes().size());
        assertTrue(report.hasCriticalFindings());
        assertTrue(report.hasFinding(FindingCode.FULL_TABLE_SCAN));
        assertTrue(report.hasFinding(FindingCode.FILESORT));
        assertTrue(report.hasFinding(FindingCode.TEMPORARY_TABLE));
        assertTrue(report.hasFinding(FindingCode.HIGH_ROWS_SCANNED));
        assertEquals(85000L, report.maxEstimatedRows());
    }

    @Test
    void parsesMysqlVerticalFormatAndDetectsFullIndexScan() {
        String vertical = """
                *************************** 1. row ***************************
                           id: 1
                  select_type: SIMPLE
                        table: users
                         type: index
                possible_keys: idx_users_email
                          key: idx_users_email
                         rows: 2500
                        Extra: Using index; Using filesort
                """;

        ExplainAnalysisReport report = SqlExplainPlanAnalyzer.analyze(vertical);

        assertEquals(PlanDialect.MYSQL, report.detectedDialect());
        assertFalse(report.hasCriticalFindings());
        assertTrue(report.hasFinding(FindingCode.FULL_INDEX_SCAN));
        assertTrue(report.hasFinding(FindingCode.FILESORT));
    }

    @Test
    void reportsHealthyForSelectiveIndexOnlyScan() {
        String healthyPg = """
                Index Only Scan using idx_orders_tenant_id on orders  (cost=0.42..8.44 rows=12 width=16) (actual time=0.02..0.04 rows=10 loops=1)
                """;

        ExplainAnalysisReport report = SqlExplainPlanAnalyzer.analyze(healthyPg);

        assertEquals(PlanDialect.POSTGRES, report.detectedDialect());
        assertTrue(report.isHealthy());
        assertTrue(report.findings().isEmpty());
        assertTrue(report.summary().contains("critical=0, warning=0"));
    }

    @Test
    void rejectsBlankOrUnrecognizedExplainInput() {
        assertThrows(IllegalArgumentException.class, () -> SqlExplainPlanAnalyzer.analyze("   "));
        assertThrows(IllegalArgumentException.class, () -> SqlExplainPlanAnalyzer.analyze("just some random text"));
    }
}
