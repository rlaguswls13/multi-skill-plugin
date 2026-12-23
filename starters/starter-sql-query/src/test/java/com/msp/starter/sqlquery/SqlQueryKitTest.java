package com.msp.starter.sqlquery;

import com.msp.sql.batchinsert.InsertChunk;
import com.msp.sql.bulkupdate.BulkUpdateQuery;
import com.msp.sql.ddldiff.ColumnSpec;
import com.msp.sql.ddldiff.DdlDialect;
import com.msp.sql.ddldiff.IndexSpec;
import com.msp.sql.ddldiff.MigrationPlan;
import com.msp.sql.ddldiff.TableSnapshot;
import com.msp.sql.dialecttrans.TargetDialect;
import com.msp.sql.erd.Cardinality;
import com.msp.sql.erd.ErdColumn;
import com.msp.sql.erd.ErdSchema;
import com.msp.sql.erd.ErdTable;
import com.msp.sql.explain.ExplainAnalysisReport;
import com.msp.sql.explain.FindingCode;
import com.msp.sql.explain.PlanDialect;
import com.msp.sql.fingerprint.SqlFingerprint;
import com.msp.sql.flyway.MigrationFile;
import com.msp.sql.flyway.MigrationValidationReport;
import com.msp.sql.flyway.ValidationIssueType;
import com.msp.sql.indexadvisor.ColumnStats;
import com.msp.sql.indexadvisor.IndexRecommendation;
import com.msp.sql.indexadvisor.QueryPattern;
import com.msp.sql.likeescape.LikePattern;
import com.msp.sql.orderbyguard.NullsOrder;
import com.msp.sql.orderbyguard.OrderByWhitelistGuard;
import com.msp.sql.orderbyguard.SortDirection;
import com.msp.sql.orderbyguard.SortSpec;
import com.msp.sql.paging.PagedQuery;
import com.msp.sql.paging.SqlDialect;
import com.msp.sql.tenantguard.TenantGuardedQuery;
import com.msp.sql.tenantguard.TenantIsolationException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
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

    // -------------------------------------------------------------------------
    // Batch 2 Integration Tests
    // -------------------------------------------------------------------------

    @Test
    void translatesDialectsViaFacade() {
        String mysql = "SELECT `id`, IFNULL(`title`, 'untitled'), NOW() FROM `posts`";
        assertEquals(
                "SELECT \"id\", COALESCE(\"title\", 'untitled'), CURRENT_TIMESTAMP FROM \"posts\"",
                SqlQueryKit.translateDialect(mysql, TargetDialect.POSTGRES));
        assertEquals(
                "SELECT [id], ISNULL([title], 'untitled'), GETDATE() FROM [posts]",
                SqlQueryKit.translateDialect(mysql, TargetDialect.MSSQL));
    }

    @Test
    void buildsBulkUpdateCaseQueryViaFacade() {
        Map<Long, Integer> stockMap = new LinkedHashMap<>();
        stockMap.put(101L, 50);
        stockMap.put(102L, 0);

        BulkUpdateQuery single = SqlQueryKit.bulkUpdateSingleColumn("inventory", "sku_id", "qty", stockMap);
        assertEquals(
                "UPDATE inventory SET qty = CASE sku_id WHEN ? THEN ? WHEN ? THEN ? END WHERE sku_id IN (?, ?)",
                single.sql());
        assertEquals(List.of(101L, 50, 102L, 0, 101L, 102L), single.parameters());

        BulkUpdateQuery multi = SqlQueryKit.bulkUpdateForTable("inventory", "sku_id")
                .columns("qty", "status")
                .row(101L, Map.of("qty", 50, "status", "ACTIVE"))
                .row(102L, Map.of("qty", 0))
                .build();
        assertTrue(multi.sql().contains("ELSE status END"));
        assertEquals(2, multi.rowCount());
    }

    @Test
    void injectsSoftDeleteFilterPreservingPrecedenceViaFacade() {
        String sql = "SELECT u.id FROM users u WHERE u.role = 'ADMIN' OR u.role = 'STAFF' ORDER BY u.id LIMIT 10";
        String filtered = SqlQueryKit.injectSoftDelete(sql, "u");

        assertEquals(
                "SELECT u.id FROM users u WHERE (u.role = 'ADMIN' OR u.role = 'STAFF') AND u.deleted_at IS NULL ORDER BY u.id LIMIT 10",
                filtered);
        assertTrue(SqlQueryKit.hasSoftDeleteFilter(filtered, "deleted_at"));
    }

    @Test
    void enforcesAndVerifiesMultiTenantIsolationViaFacade() {
        String unsafe = "DELETE FROM invoices WHERE status = ? OR overdue = true";
        assertThrows(TenantIsolationException.class, () -> SqlQueryKit.verifyTenantIsolated(unsafe));

        TenantGuardedQuery guarded = SqlQueryKit.injectTenantGuard(unsafe);
        assertEquals(
                "DELETE FROM invoices WHERE (status = ? OR overdue = true) AND tenant_id = ?",
                guarded.sql());
        assertTrue(guarded.injected());
        assertEquals(2, guarded.tenantBindIndex());
        assertTrue(SqlQueryKit.hasTenantPredicate(guarded.sql()));
        assertDoesNotThrow(() -> SqlQueryKit.verifyTenantIsolated(guarded.sql()));
    }

    @Test
    void inlinesBindParametersForDebugLoggingViaFacade() {
        String sql = "SELECT * FROM audit_logs WHERE note = 'why?' AND actor = ? AND created_on = ? AND at = ? AND err = ?";
        String logged = SqlQueryKit.inlineBindParams(
                sql,
                "O'Connor",
                LocalDate.of(2026, 4, 8),
                Instant.parse("2026-04-08T09:00:00Z"),
                null
        );

        assertEquals(
                "SELECT * FROM audit_logs WHERE note = 'why?' AND actor = 'O''Connor' AND created_on = '2026-04-08' "
                        + "AND at = '2026-04-08T09:00:00Z' AND err = NULL",
                logged);
    }

    @Test
    void endToEndMultiTenantSoftDeleteDialectAndDebugLoggingWorkflow() {
        // 1. Start from a MySQL-style SELECT with OR predicate
        String rawMysql = "SELECT `o`.`id`, IFNULL(`o`.`memo`, 'none') FROM `orders` `o` WHERE `o`.`status` = ? OR `o`.`priority` = ? ORDER BY `o`.`id` DESC";

        // 2. Translate to PostgreSQL
        String pgSql = SqlQueryKit.translateDialect(rawMysql, TargetDialect.POSTGRES);

        // 3. Inject soft-delete filter & multi-tenant guard
        String withSoftDelete = SqlQueryKit.injectSoftDelete(pgSql, "o");
        TenantGuardedQuery guarded = SqlQueryKit.injectTenantGuard(withSoftDelete, "o");
        SqlQueryKit.verifyTenantIsolated(guarded.sql());

        // 4. Paginate for PostgreSQL
        PagedQuery paged = SqlQueryKit.paginateParameterized(guarded.sql(), SqlDialect.POSTGRES, 20, 0);

        // 5. Render debug SQL log with all 5 bound parameters
        String debugSql = SqlQueryKit.inlineBindParams(
                paged.sql(),
                "PAID", 1, 9001L, 20L, 0L);

        assertTrue(debugSql.contains("COALESCE(\"o\".\"memo\", 'none')"));
        assertTrue(debugSql.contains("o.deleted_at IS NULL"));
        assertTrue(debugSql.contains("o.tenant_id = 9001"));
        assertTrue(debugSql.endsWith("LIMIT 20 OFFSET 0"));
    }

    // -------------------------------------------------------------------------
    // Batch 3 Integration Tests (Schema Evolution, ERD, Indexing & EXPLAIN)
    // -------------------------------------------------------------------------

    @Test
    void generatesTableDiffDdlViaFacade() {
        TableSnapshot v1 = TableSnapshot.builder("orders")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .column(ColumnSpec.of("status", "VARCHAR(20)"))
                .build();
        TableSnapshot v2 = TableSnapshot.builder("orders")
                .column(ColumnSpec.primaryKey("id", "BIGINT"))
                .column(ColumnSpec.withDefault("status", "VARCHAR(32)", false, "'NEW'"))
                .column(ColumnSpec.notNull("tenant_id", "BIGINT"))
                .index(IndexSpec.of("idx_orders_tenant_status", List.of("tenant_id", "status")))
                .build();

        MigrationPlan plan = SqlQueryKit.diffTableDdl(v1, v2, DdlDialect.POSTGRES);
        assertFalse(plan.isEmpty());
        assertFalse(plan.hasDestructiveChanges());
        assertTrue(plan.toSqlScript().contains("ADD COLUMN \"tenant_id\" BIGINT NOT NULL;"));
        assertTrue(plan.toSqlScript().contains("CREATE INDEX \"idx_orders_tenant_status\" ON \"orders\" (\"tenant_id\", \"status\");"));
    }

    @Test
    void sortsAndValidatesFlywayMigrationsViaFacade() {
        List<String> files = List.of(
                "V1_10__add_indexes.sql",
                "V1_2__create_orders.sql",
                "V1__init.sql",
                "R__reporting_views.sql"
        );

        List<MigrationFile> sorted = SqlQueryKit.sortFlywayMigrations(files);
        assertEquals(List.of(
                "V1__init.sql",
                "V1_2__create_orders.sql",
                "V1_10__add_indexes.sql",
                "R__reporting_views.sql"
        ), sorted.stream().map(MigrationFile::fileName).toList());

        MigrationValidationReport report = SqlQueryKit.validateFlywayMigrations(List.of(
                "V1__init.sql",
                "V3__skip_two.sql"
        ));
        assertFalse(report.isValid());
        assertEquals(ValidationIssueType.VERSION_GAP, report.issues().get(0).type());
    }

    @Test
    void exportsSchemaErdToMermaidViaFacade() {
        ErdSchema schema = ErdSchema.builder()
                .table(ErdTable.builder("users")
                        .column(ErdColumn.pk("id", "BIGINT"))
                        .column(ErdColumn.uk("email", "VARCHAR(255)"))
                        .build())
                .table(ErdTable.builder("orders")
                        .column(ErdColumn.pk("id", "BIGINT"))
                        .column(ErdColumn.fk("user_id", "BIGINT"))
                        .build())
                .relationship("users", "orders", Cardinality.ONE_TO_ZERO_OR_MORE, "places")
                .build();

        String mermaid = SqlQueryKit.exportMermaidErd(schema);
        assertTrue(mermaid.startsWith("erDiagram"));
        assertTrue(mermaid.contains("BIGINT id PK"));
        assertTrue(mermaid.contains("users ||--o{ orders : \"places\""));
    }

    @Test
    void advisesCompositeCoveringIndexViaFacade() {
        QueryPattern pattern = QueryPattern.forTable("orders")
                .whereEq("status")
                .whereEq("tenant_id")
                .whereRange("created_at")
                .select("id", "total_amount")
                .build();

        IndexRecommendation rec = SqlQueryKit.adviseIndex(pattern, List.of(
                ColumnStats.of("status", 4, 1_000_000),
                ColumnStats.of("tenant_id", 2_000, 1_000_000),
                ColumnStats.of("created_at", 800_000, 1_000_000)
        ));

        assertTrue(rec.covering());
        assertEquals(List.of("tenant_id", "status", "created_at"), rec.keyColumns());
        assertEquals(List.of("id", "total_amount"), rec.includeColumns());
        assertTrue(rec.createIndexDdl().contains("INCLUDE (id, total_amount)"));
    }

    @Test
    void analyzesExplainPlanAndFeedsIntoIndexAdvisorWorkflowViaFacade() {
        String slowMysqlExplain = """
                +----+-------------+--------+------+------+---------------+------+---------+------+-------+----------+-----------------------------+
                | id | select_type | table  | type | key  | possible_keys | ref  | rows    | Extra                       |
                +----+-------------+--------+------+------+---------------+------+---------+------+-------+----------+-----------------------------+
                |  1 | SIMPLE      | orders | ALL  | NULL | NULL          | NULL | 120000  | Using where; Using filesort |
                +----+-------------+--------+------+------+---------------+------+---------+------+-------+----------+-----------------------------+
                """;

        ExplainAnalysisReport report = SqlQueryKit.analyzeExplainPlan(slowMysqlExplain, PlanDialect.MYSQL);
        assertTrue(report.hasCriticalFindings());
        assertTrue(report.hasFinding(FindingCode.FULL_TABLE_SCAN));
        assertTrue(report.hasFinding(FindingCode.FILESORT));

        // Follow up with composite index recommendation for the bottlenecked table
        IndexRecommendation rec = SqlQueryKit.adviseIndex(
                QueryPattern.forTable("orders")
                        .whereEq("tenant_id")
                        .orderBy("created_at")
                        .build(),
                List.of(ColumnStats.of("tenant_id", 500, 120_000))
        );
        assertEquals(List.of("tenant_id", "created_at"), rec.keyColumns());
    }

    record Batch4UserRow(long userId, String fullName) {}

    @Test
    void batch4SqlSkillsThroughFacade() {
        var det = SqlQueryKit.newDeadlockDetector();
        det.addWaitEdge("T1", "T2");
        det.addWaitEdge("T2", "T1");
        assertTrue(det.detectDeadlock().isPresent());

        String sql = SqlQueryKit.buildOptimisticUpdateSql("orders", "id", "ver", List.of("status"));
        assertTrue(sql.contains("ver = ver + 1"));

        var outbox = SqlQueryKit.newOutboxDispatcher(3, java.time.Clock.systemUTC());
        outbox.enqueue("o1", "Order", "1", "Paid", "{}");
        assertEquals(1, outbox.dispatchBatch(5, r -> {}).published());

        var saga = SqlQueryKit.newSagaLedger().step("s1", () -> {}, () -> {}).execute("sg1");
        assertEquals(com.msp.sql.saga.SagaCompensationLedger.SagaStatus.COMPLETED, saga.status());

        Batch4UserRow u = SqlQueryKit.mapRowToRecord(Map.of("user_id", 9, "full_name", "Park"), Batch4UserRow.class);
        assertEquals(9L, u.userId());
        assertEquals("Park", u.fullName());
    }

    @Test
    void batch5SqlSkillsThroughFacade() {
        var tracker = SqlQueryKit.newConnectionLeakTracker(java.time.Clock.systemUTC(), java.time.Duration.ofSeconds(10));
        tracker.onBorrow("c1");
        assertTrue(tracker.onReturn("c1"));

        var router = SqlQueryKit.newReadWriteRouter("primary", List.of("ro-1"));
        assertEquals("ro-1", router.route("SELECT 1", false, false).datasourceName());

        var parsed = SqlQueryKit.parseJdbcUrl("jdbc:postgresql://localhost:5432/mydb");
        assertEquals("mydb", parsed.database());

        assertEquals("1\ta\n", SqlQueryKit.formatPostgresCopyRow(List.of(1, "a")));

        String pivot = SqlQueryKit.buildPivotCrosstabSql("sales", List.of("region"), "q", List.of("Q1"),
                com.msp.sql.pivot.PivotCrosstabQueryBuilder.Aggregate.SUM, "amt");
        assertTrue(pivot.contains("SUM(CASE WHEN q = 'Q1'"));
    }

    @Test
    void batch6SqlSkillsThroughFacade() {
        var tq = SqlQueryKit.buildTemporalAsOf("prices", List.of("sku"),
                Instant.parse("2026-01-01T00:00:00Z"),
                com.msp.sql.temporal.TemporalAsOfQueryBuilder.Dialect.ANSI_SYSTEM_TIME);
        assertTrue(tq.sql().contains("FOR SYSTEM_TIME AS OF ?"));

        var ct = SqlQueryKit.newClosureTable();
        ct.addRoot("r");
        ct.addChild("r", "c");
        assertEquals(List.of("c"), ct.descendantsOf("r"));

        var mp = SqlQueryKit.newMaterializedPathHelper();
        assertEquals("/r/c/", mp.childPath(mp.rootPath("r"), "c"));

        var ns = SqlQueryKit.computeNestedSet(new com.msp.sql.nestedset.NestedSetCalculator.TreeNode(
                "r", List.of(com.msp.sql.nestedset.NestedSetCalculator.TreeNode.leaf("c"))));
        assertEquals(4, ns.get("r").rgt());

        String fts = SqlQueryKit.newFulltextQueryBuilder().must("java").mustNot("old")
                .build(com.msp.sql.fulltext.FulltextBooleanQueryBuilder.Engine.POSTGRES_TSQUERY);
        assertEquals("java & !old", fts);
    }

    @Test
    void batch7SqlSkillsThroughFacade() {
        assertEquals("java:* & sql:*", SqlQueryKit.buildSafeTsQuery(
                "java & sql!", com.msp.sql.tsquery.TsQuerySanitizerBuilder.JoinMode.AND, true));

        var parts = SqlQueryKit.planMonthlyRangePartitions(
                "events", java.time.YearMonth.of(2026, 1), 2,
                com.msp.sql.partition.RangePartitionDdlPlanner.Dialect.POSTGRESQL);
        assertEquals(2, parts.size());

        var shard = SqlQueryKit.newHashShardMapper(List.of("db-0", "db-1"));
        assertNotNull(shard.route("order-1").physicalNode());

        var diff = SqlQueryKit.extractCdcRowDiff(
                Map.of("id", 1, "st", "A"), Map.of("id", 1, "st", "B"), java.util.Set.of());
        assertEquals(com.msp.sql.cdcdiff.CdcRowDiffExtractor.Operation.UPDATE, diff.operation());

        String trg = SqlQueryKit.generateAuditTriggerDdl(
                "orders", "orders_audit", "id",
                com.msp.sql.audittrigger.AuditTriggerDdlGenerator.Dialect.POSTGRESQL);
        assertTrue(trg.contains("CREATE TRIGGER trg_audit_orders"));
    }

    @Test
    void batch8SqlSkillsThroughFacade() {
        var stripped = SqlQueryKit.stripSqlComments("SELECT /*+ FULL(t) */ 1 -- note");
        assertEquals(List.of("FULL(t)"), stripped.optimizerHints());

        assertEquals(2, SqlQueryKit.splitSqlScript("SELECT 1; SELECT 2;").size());

        var topo = SqlQueryKit.newTableDependencySorter().addForeignKey("orders", "users");
        assertEquals(List.of("users", "orders"), topo.createOrder());

        String seed = SqlQueryKit.newSqlSeedGenerator("items").column("id", i -> i).generateInsertSql(2);
        assertTrue(seed.contains("(2);"));

        assertEquals("a <=> b", SqlQueryKit.buildNullSafeEqualsSql(
                "a", "b", com.msp.sql.nullsafe.SqlNullSafePredicateBuilder.Dialect.MYSQL));
    }

    @Test
    void batch9SqlSkillsThroughFacade() {
        String cur = SqlQueryKit.encodeCompositeCursor(Map.of("id", "42"));
        assertEquals("42", com.msp.sql.compcursor.CompositeKeyCursorCodec.decode(cur).get("id"));

        var now = java.time.Instant.parse("2026-12-01T00:00:00Z");
        assertEquals(3, SqlQueryKit.newQueryTimeoutBudget(
                now.plusSeconds(4), java.time.Duration.ofSeconds(1), 10, java.time.Clock.fixed(now, java.time.ZoneOffset.UTC))
                .nextJdbcTimeoutSeconds());

        assertEquals("u.id AS id", SqlQueryKit.newDynamicProjection(Map.of("id", "u.id"), List.of("id"))
                .buildSelectClause(List.of("id"), true));
        assertEquals("GROUP BY ROLLUP (a, b)", SqlQueryKit.buildGroupByRollup(List.of("a", "b")));
        assertTrue(SqlQueryKit.newAnsiMergeInto("t", "tgt").usingTable("s", "src").onKey("id").build().startsWith("MERGE INTO t tgt"));
    }

    @Test
    void batch10SqlSkillsThroughFacade() {
        assertTrue(SqlQueryKit.insertWithReturningClause(
                com.msp.sql.returning.SqlReturningClauseHelper.Dialect.POSTGRESQL,
                "items", List.of("name"), List.of("id")).endsWith("RETURNING id"));
        assertEquals(SqlQueryKit.advisoryLockKey64("job"), SqlQueryKit.advisoryLockKey64("job"));
        assertEquals("{call sp(?)}", SqlQueryKit.newStoredProcCall("sp", false).in("a", "INT", 1).build().jdbcEscapeSql());
        assertTrue(SqlQueryKit.compareSqlResultRows(
                List.of(Map.of("id", 1)), List.of(Map.of("id", 1)), "id").identical());
        var digest = SqlQueryKit.newSlowQueryDigest();
        digest.record("SELECT * FROM t WHERE id = 1", 100);
        assertEquals(1, digest.topByTotalTime(1).size());
    }
}
