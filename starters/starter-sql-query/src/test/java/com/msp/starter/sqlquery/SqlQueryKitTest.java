package com.msp.starter.sqlquery;

import com.msp.sql.batchinsert.InsertChunk;
import com.msp.sql.fingerprint.SqlFingerprint;
import com.msp.sql.likeescape.LikePattern;
import com.msp.sql.orderbyguard.NullsOrder;
import com.msp.sql.orderbyguard.OrderByWhitelistGuard;
import com.msp.sql.orderbyguard.SortDirection;
import com.msp.sql.orderbyguard.SortSpec;
import com.msp.sql.paging.PagedQuery;
import com.msp.sql.paging.SqlDialect;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SqlQueryKitTest {

    @Test
    void paginatesQueriesAcrossDialectsViaFacade() {
        String sql = "SELECT id, title FROM articles ORDER BY published_at DESC";

        assertEquals(
                sql + " LIMIT 20 OFFSET 40",
                SqlQueryKit.paginate(sql, SqlDialect.POSTGRES, 20, 40));

        PagedQuery oracle = SqlQueryKit.paginateParameterized(sql, SqlDialect.ORACLE_12C, 20, 40);
        assertEquals(sql + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY", oracle.sql());
        assertEquals(List.of(40L, 20L), oracle.parameters());

        String mssqlAuto = SqlQueryKit.paginate("SELECT id FROM articles", SqlDialect.MSSQL, 10, 0, true);
        assertEquals("SELECT id FROM articles ORDER BY (SELECT NULL) OFFSET 0 ROWS FETCH NEXT 10 ROWS ONLY", mssqlAuto);
    }

    @Test
    void chunksBatchInsertsRespectingBindLimitsViaFacade() {
        List<String> cols = List.of("id", "sku", "price");
        List<List<Object>> rows = List.of(
                List.of(1, "SKU-1", 1000),
                List.of(2, "SKU-2", 2000),
                List.of(3, "SKU-3", 3000)
        );

        // maxBindParameters = 6 with 3 columns => max 2 rows per chunk
        List<InsertChunk> chunks = SqlQueryKit.chunkBatchInsert("products", cols, rows, 100, 6);
        assertEquals(2, chunks.size());
        assertEquals("INSERT INTO products (id, sku, price) VALUES (?, ?, ?), (?, ?, ?)", chunks.get(0).sql());
        assertEquals(6, chunks.get(0).parameterCount());
        assertEquals("INSERT INTO products (id, sku, price) VALUES (?, ?, ?)", chunks.get(1).sql());
        assertEquals(3, chunks.get(1).parameterCount());
    }

    @Test
    void fingerprintsEquivalentQueriesToIdenticalSha256ViaFacade() {
        SqlFingerprint fp1 = SqlQueryKit.fingerprintSql(
                "/* req=1 */ SELECT * FROM orders WHERE tenant_id = 42 AND status IN ('NEW', 'PAID')");
        SqlFingerprint fp2 = SqlQueryKit.fingerprintSql(
                "select * from orders where tenant_id = 999 and status in ('CANCELLED')");

        assertEquals("select * from orders where tenant_id = ? and status in (?+)", fp1.normalizedSql());
        assertEquals(fp1.sha256Id(), fp2.sha256Id());
        assertEquals(fp1.shortId(), fp2.shortId());
    }

    @Test
    void guardsDynamicOrderByAndRejectsInjectionViaFacade() {
        OrderByWhitelistGuard guard = SqlQueryKit.orderByGuard(Map.of(
                "createdAt", "p.created_at",
                "price", "p.unit_price"
        ));

        String safeOrder = guard.buildClause(
                SortSpec.of("price", SortDirection.ASC, NullsOrder.NULLS_LAST),
                SortSpec.desc("createdAt")
        );
        assertEquals("ORDER BY p.unit_price ASC NULLS LAST, p.created_at DESC", safeOrder);

        assertThrows(IllegalArgumentException.class,
                () -> guard.parseAndBuild("price; DROP TABLE products--"));
    }

    @Test
    void escapesLikeWildcardsAndBuildsSqlPredicateViaFacade() {
        LikePattern pattern = SqlQueryKit.likeContains("50%_discount[vip]", '!');
        assertEquals("%50!%!_discount![vip]%", pattern.pattern());
        assertEquals("p.name LIKE ? ESCAPE '!'", pattern.toSqlPredicate("p.name"));
        assertEquals("100\\%\\_safe", SqlQueryKit.escapeLike("100%_safe"));
    }

    @Test
    void endToEndSearchSortPaginateAndFingerprintWorkflow() {
        // 1. Escape untrusted search keyword for LIKE
        LikePattern search = SqlQueryKit.likeContains("promo_50%");

        // 2. Validate untrusted sort query param against whitelist
        OrderByWhitelistGuard guard = SqlQueryKit.orderByGuard()
                .allow("createdAt", "p.created_at")
                .allow("name", "p.name")
                .defaultOrder(SortSpec.desc("createdAt"))
                .build();
        String orderBy = guard.parseAndBuild("-createdAt, name:asc");

        // 3. Assemble base SELECT and paginate for MSSQL (safe because ORDER BY is guaranteed)
        String baseSql = "SELECT p.id, p.name FROM products p WHERE "
                + search.toSqlPredicate("p.name") + " " + orderBy;
        PagedQuery paged = SqlQueryKit.paginateParameterized(baseSql, SqlDialect.MSSQL, 20, 40);

        assertEquals(
                "SELECT p.id, p.name FROM products p WHERE p.name LIKE ? ESCAPE '\\' "
                        + "ORDER BY p.created_at DESC, p.name ASC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                paged.sql());
        assertEquals(List.of(40L, 20L), paged.parameters());
        assertEquals("%promo\\_50\\%%", search.pattern());

        // 4. Fingerprint the generated SQL for APM / slow-query telemetry
        SqlFingerprint fp = SqlQueryKit.fingerprintSql(paged.sql());
        assertTrue(fp.normalizedSql().contains("like ? escape ?"));
        assertEquals(64, fp.sha256Id().length());
    }
}
