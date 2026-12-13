package com.msp.sql.indexadvisor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqlIndexSelectivityAdvisorTest {

    @Test
    void ordersCompositeIndexBySelectivityAndEsrRule() {
        QueryPattern pattern = QueryPattern.forTable("orders")
                .whereEq("status")
                .whereEq("tenant_id")
                .whereEq("customer_id")
                .whereRange("created_at")
                .build();

        List<ColumnStats> stats = List.of(
                ColumnStats.of("status", 5, 1_000_000),
                ColumnStats.of("tenant_id", 200, 1_000_000),
                ColumnStats.of("customer_id", 150_000, 1_000_000),
                ColumnStats.of("created_at", 900_000, 1_000_000)
        );

        IndexRecommendation rec = SqlIndexSelectivityAdvisor.advise(pattern, stats);

        assertTrue(rec.hasRecommendation());
        // Highest selectivity equality first, range last
        assertEquals(List.of("customer_id", "tenant_id", "status", "created_at"), rec.keyColumns());
        assertEquals(
                "CREATE INDEX idx_orders_customer_id_tenant_id_status_created_at ON orders (customer_id, tenant_id, status, created_at);",
                rec.createIndexDdl()
        );
    }

    @Test
    void recommendsCoveringIndexWithIncludeColumnsForSelectProjection() {
        QueryPattern pattern = QueryPattern.forTable("invoices")
                .whereEq("tenant_id")
                .orderBy("issued_at")
                .select("id", "total_amount", "currency")
                .build();

        IndexRecommendation rec = SqlIndexSelectivityAdvisor.advise(pattern, List.of(
                ColumnStats.of("tenant_id", 500, 500_000),
                ColumnStats.of("issued_at", 400_000, 500_000)
        ));

        assertTrue(rec.covering());
        assertEquals(List.of("tenant_id", "issued_at"), rec.keyColumns());
        assertEquals(List.of("id", "total_amount", "currency"), rec.includeColumns());
        assertEquals(
                "CREATE INDEX idx_invoices_tenant_id_issued_at ON invoices (tenant_id, issued_at) INCLUDE (id, total_amount, currency);",
                rec.createIndexDdl()
        );
    }

    @Test
    void placesOrderByBeforeRangeAndEmitsTradeoffWarning() {
        QueryPattern pattern = QueryPattern.forTable("events")
                .whereEq("app_id")
                .whereRange("occurred_at")
                .orderBy("priority")
                .build();

        IndexRecommendation rec = SqlIndexSelectivityAdvisor.advise(pattern, List.of());

        assertEquals(List.of("app_id", "priority", "occurred_at"), rec.keyColumns());
        assertTrue(rec.warnings().stream().anyMatch(w -> w.contains("ESR rule")));
    }

    @Test
    void excludesLeadingWildcardLikeAndWarnsAboutSelectStar() {
        QueryPattern pattern = QueryPattern.forTable("articles")
                .whereEq("category_id")
                .whereLikeWildcard("body")
                .select("*")
                .build();

        IndexRecommendation rec = SqlIndexSelectivityAdvisor.advise(pattern, List.of(
                ColumnStats.of("category_id", 100, 10_000)
        ));

        assertEquals(List.of("category_id"), rec.keyColumns());
        assertFalse(rec.covering());
        assertTrue(rec.warnings().stream().anyMatch(w -> w.contains("Leading-wildcard LIKE")));
        assertTrue(rec.warnings().stream().anyMatch(w -> w.contains("SELECT *")));
    }

    @Test
    void handlesUnindexablePatternAndLowSelectivityWarning() {
        QueryPattern emptyPattern = QueryPattern.forTable("logs")
                .whereLikeWildcard("message")
                .build();
        IndexRecommendation none = SqlIndexSelectivityAdvisor.advise(emptyPattern, List.of());
        assertFalse(none.hasRecommendation());
        assertEquals("", none.createIndexDdl());

        QueryPattern lowSelPattern = QueryPattern.forTable("users")
                .whereEq("is_active")
                .build();
        IndexRecommendation lowSel = SqlIndexSelectivityAdvisor.advise(lowSelPattern, List.of(
                ColumnStats.of("is_active", 2, 1_000_000)
        ));
        assertTrue(lowSel.warnings().stream().anyMatch(w -> w.contains("very low selectivity")));
    }
}
