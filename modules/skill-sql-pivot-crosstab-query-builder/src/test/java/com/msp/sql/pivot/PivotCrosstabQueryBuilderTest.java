package com.msp.sql.pivot;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PivotCrosstabQueryBuilderTest {

    @Test
    void buildsPortableSumCaseWhenCrosstabQuery() {
        String sql = PivotCrosstabQueryBuilder.build(
                "sales",
                List.of("region"),
                "quarter",
                List.of("Q1", "Q2"),
                PivotCrosstabQueryBuilder.Aggregate.SUM,
                "amount");
        assertEquals(
                "SELECT region, SUM(CASE WHEN quarter = 'Q1' THEN amount ELSE 0 END) AS q1, "
                        + "SUM(CASE WHEN quarter = 'Q2' THEN amount ELSE 0 END) AS q2 FROM sales GROUP BY region",
                sql);
    }

    @Test
    void buildsCountPivotWithNumericPrefixedAlias() {
        String sql = PivotCrosstabQueryBuilder.build(
                "events", List.of("app"), "year", List.of("2026"), PivotCrosstabQueryBuilder.Aggregate.COUNT, "id");
        assertTrue(sql.contains("COUNT(CASE WHEN year = '2026' THEN id END) AS p_2026"));
    }

    @Test
    void rejectsSqlInjectionInIdentifiers() {
        assertThrows(IllegalArgumentException.class, () -> PivotCrosstabQueryBuilder.build(
                "sales; DROP TABLE users", List.of("region"), "q", List.of("Q1"),
                PivotCrosstabQueryBuilder.Aggregate.SUM, "amount"));
    }
}
