package com.msp.starter.sqlquery;

import com.msp.sql.batchinsert.InsertChunk;
import com.msp.sql.batchinsert.SqlBatchInsertChunker;
import com.msp.sql.bulkupdate.BulkUpdateQuery;
import com.msp.sql.bulkupdate.SqlBulkUpdateCaseBuilder;
import com.msp.sql.ddldiff.DdlDialect;
import com.msp.sql.ddldiff.MigrationPlan;
import com.msp.sql.ddldiff.SchemaSnapshot;
import com.msp.sql.ddldiff.SqlDdlDiffGenerator;
import com.msp.sql.ddldiff.TableSnapshot;
import com.msp.sql.dialecttrans.SqlDialectTranslator;
import com.msp.sql.dialecttrans.TargetDialect;
import com.msp.sql.erd.ErdRelationship;
import com.msp.sql.erd.ErdSchema;
import com.msp.sql.erd.ErdTable;
import com.msp.sql.erd.MermaidErdExporter;
import com.msp.sql.explain.ExplainAnalysisReport;
import com.msp.sql.explain.ExplainAnalyzerThresholds;
import com.msp.sql.explain.PlanDialect;
import com.msp.sql.explain.SqlExplainPlanAnalyzer;
import com.msp.sql.fingerprint.SqlFingerprint;
import com.msp.sql.fingerprint.SqlFingerprintNormalizer;
import com.msp.sql.flyway.FlywayVersionSorter;
import com.msp.sql.flyway.MigrationFile;
import com.msp.sql.flyway.MigrationValidationReport;
import com.msp.sql.indexadvisor.ColumnStats;
import com.msp.sql.indexadvisor.IndexRecommendation;
import com.msp.sql.indexadvisor.QueryPattern;
import com.msp.sql.indexadvisor.SqlIndexSelectivityAdvisor;
import com.msp.sql.likeescape.LikePattern;
import com.msp.sql.likeescape.SqlLikeWildcardEscaper;
import com.msp.sql.orderbyguard.OrderByWhitelistGuard;
import com.msp.sql.paging.PagedQuery;
import com.msp.sql.paging.SqlDialect;
import com.msp.sql.paging.SqlPaginationRewriter;
import com.msp.sql.paraminliner.SqlBindParamInliner;
import com.msp.sql.softdelete.SqlSoftDeleteFilterInjector;
import com.msp.sql.tenantguard.SqlTenantGuard;
import com.msp.sql.tenantguard.TenantGuardedQuery;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Unified zero-dependency facade for Group G04 (SQL, Relational DB, Query &amp; Transaction).
 *
 * <p>Aggregates:
 * <ul>
 *     <li>Dialect-aware SQL pagination rewriting ({@link SqlPaginationRewriter})</li>
 *     <li>Multi-row parameterized batch INSERT chunking ({@link SqlBatchInsertChunker})</li>
 *     <li>SQL query fingerprint normalization &amp; SHA-256 ID ({@link SqlFingerprintNormalizer})</li>
 *     <li>Whitelist-guarded dynamic {@code ORDER BY} builder ({@link OrderByWhitelistGuard})</li>
 *     <li>SQL {@code LIKE} wildcard escaper &amp; pattern builder ({@link SqlLikeWildcardEscaper})</li>
 *     <li>Lightweight SQL dialect translator ({@link SqlDialectTranslator})</li>
 *     <li>Single-query parameterized bulk {@code UPDATE ... CASE} builder ({@link SqlBulkUpdateCaseBuilder})</li>
 *     <li>Safe {@code deleted_at IS NULL} soft-delete filter injector ({@link SqlSoftDeleteFilterInjector})</li>
 *     <li>Multi-tenant {@code tenant_id = ?} predicate injector &amp; verifier ({@link SqlTenantGuard})</li>
 *     <li>Debugging-only {@code PreparedStatement} {@code ?} bind param inliner ({@link SqlBindParamInliner})</li>
 *     <li>Schema/table snapshot diff &amp; ALTER DDL migration generator ({@link SqlDdlDiffGenerator})</li>
 *     <li>Flyway-style migration filename parser, version sorter &amp; validator ({@link FlywayVersionSorter})</li>
 *     <li>Table/FK metadata to Mermaid {@code erDiagram} exporter ({@link MermaidErdExporter})</li>
 *     <li>Composite B-Tree &amp; covering index selectivity advisor ({@link SqlIndexSelectivityAdvisor})</li>
 *     <li>MySQL/PostgreSQL {@code EXPLAIN} plan cost &amp; bottleneck analyzer ({@link SqlExplainPlanAnalyzer})</li>
 * </ul>
 */
public final class SqlQueryKit {

    private SqlQueryKit() {
    }

    // -------------------------------------------------------------------------
    // 1. Dialect Pagination Rewriter
    // -------------------------------------------------------------------------

    public static String paginate(String sql, SqlDialect dialect, long limit, long offset) {
        return SqlPaginationRewriter.rewrite(sql, dialect, limit, offset);
    }

    public static String paginate(String sql, SqlDialect dialect, long limit, long offset, boolean mssqlAutoOrderBy) {
        return SqlPaginationRewriter.rewrite(sql, dialect, limit, offset, mssqlAutoOrderBy);
    }

    public static PagedQuery paginateParameterized(String sql, SqlDialect dialect, long limit, long offset) {
        return SqlPaginationRewriter.rewriteParameterized(sql, dialect, limit, offset);
    }

    public static PagedQuery paginateParameterized(
            String sql,
            SqlDialect dialect,
            long limit,
            long offset,
            boolean mssqlAutoOrderBy
    ) {
        return SqlPaginationRewriter.rewriteParameterized(sql, dialect, limit, offset, mssqlAutoOrderBy);
    }

    // -------------------------------------------------------------------------
    // 2. Multi-Row Batch Insert Chunker
    // -------------------------------------------------------------------------

    public static List<InsertChunk> chunkBatchInsert(
            String tableName,
            List<String> columns,
            List<? extends List<?>> rows
    ) {
        return SqlBatchInsertChunker.chunk(tableName, columns, rows);
    }

    public static List<InsertChunk> chunkBatchInsert(
            String tableName,
            List<String> columns,
            List<? extends List<?>> rows,
            int maxBatchSize,
            int maxBindParameters
    ) {
        return SqlBatchInsertChunker.chunk(tableName, columns, rows, maxBatchSize, maxBindParameters);
    }

    public static List<InsertChunk> chunkBatchInsertMaps(
            String tableName,
            List<String> columns,
            List<? extends Map<String, ?>> rowMaps,
            int maxBatchSize,
            int maxBindParameters
    ) {
        return SqlBatchInsertChunker.chunkMaps(tableName, columns, rowMaps, maxBatchSize, maxBindParameters);
    }

    // -------------------------------------------------------------------------
    // 3. SQL Query Fingerprint Normalizer
    // -------------------------------------------------------------------------

    public static String normalizeSql(String sql) {
        return SqlFingerprintNormalizer.normalize(sql);
    }

    public static SqlFingerprint fingerprintSql(String sql) {
        return SqlFingerprintNormalizer.fingerprint(sql);
    }

    // -------------------------------------------------------------------------
    // 4. ORDER BY Whitelist Guard
    // -------------------------------------------------------------------------

    public static OrderByWhitelistGuard.Builder orderByGuard() {
        return OrderByWhitelistGuard.builder();
    }

    public static OrderByWhitelistGuard orderByGuard(Map<String, String> allowedMappings) {
        Objects.requireNonNull(allowedMappings, "allowedMappings must not be null");
        OrderByWhitelistGuard.Builder builder = OrderByWhitelistGuard.builder();
        allowedMappings.forEach(builder::allow);
        return builder.build();
    }

    // -------------------------------------------------------------------------
    // 5. SQL LIKE Wildcard Escaper
    // -------------------------------------------------------------------------

    public static String escapeLike(String raw) {
        return SqlLikeWildcardEscaper.escape(raw);
    }

    public static String escapeLike(String raw, char escapeChar) {
        return SqlLikeWildcardEscaper.escape(raw, escapeChar);
    }

    public static LikePattern likeStartsWith(String rawPrefix) {
        return SqlLikeWildcardEscaper.startsWith(rawPrefix);
    }

    public static LikePattern likeEndsWith(String rawSuffix) {
        return SqlLikeWildcardEscaper.endsWith(rawSuffix);
    }

    public static LikePattern likeContains(String rawSubstring) {
        return SqlLikeWildcardEscaper.contains(rawSubstring);
    }

    public static LikePattern likeContains(String rawSubstring, char escapeChar) {
        return SqlLikeWildcardEscaper.contains(rawSubstring, escapeChar);
    }

    // -------------------------------------------------------------------------
    // 6. Lightweight SQL Dialect Translator (Batch 2)
    // -------------------------------------------------------------------------

    public static String translateDialect(String sql, TargetDialect target) {
        return SqlDialectTranslator.translate(sql, target);
    }

    // -------------------------------------------------------------------------
    // 7. Single-Query Bulk UPDATE CASE Builder (Batch 2)
    // -------------------------------------------------------------------------

    public static BulkUpdateQuery bulkUpdateSingleColumn(
            String tableName,
            String idColumn,
            String targetColumn,
            Map<?, ?> idToValue
    ) {
        return SqlBulkUpdateCaseBuilder.buildSingleColumn(tableName, idColumn, targetColumn, idToValue);
    }

    public static SqlBulkUpdateCaseBuilder bulkUpdateForTable(String tableName, String idColumn) {
        return SqlBulkUpdateCaseBuilder.forTable(tableName, idColumn);
    }

    // -------------------------------------------------------------------------
    // 8. Soft-Delete Filter Injector (Batch 2)
    // -------------------------------------------------------------------------

    public static String injectSoftDelete(String sql) {
        return SqlSoftDeleteFilterInjector.inject(sql);
    }

    public static String injectSoftDelete(String sql, String tableAlias) {
        return SqlSoftDeleteFilterInjector.inject(sql, tableAlias);
    }

    public static String injectSoftDelete(String sql, String tableAlias, String deletedAtColumn) {
        return SqlSoftDeleteFilterInjector.inject(sql, tableAlias, deletedAtColumn);
    }

    public static boolean hasSoftDeleteFilter(String sql, String deletedAtColumn) {
        return SqlSoftDeleteFilterInjector.hasSoftDeleteFilter(sql, deletedAtColumn);
    }

    // -------------------------------------------------------------------------
    // 9. Multi-Tenant Predicate Injector & Verifier (Batch 2)
    // -------------------------------------------------------------------------

    public static TenantGuardedQuery injectTenantGuard(String sql) {
        return SqlTenantGuard.inject(sql);
    }

    public static TenantGuardedQuery injectTenantGuard(String sql, String tableAlias) {
        return SqlTenantGuard.inject(sql, tableAlias);
    }

    public static TenantGuardedQuery injectTenantGuard(String sql, String tableAlias, String tenantColumn) {
        return SqlTenantGuard.inject(sql, tableAlias, tenantColumn);
    }

    public static boolean hasTenantPredicate(String sql) {
        return SqlTenantGuard.hasTenantPredicate(sql);
    }

    public static void verifyTenantIsolated(String sql) {
        SqlTenantGuard.verifyTenantIsolated(sql);
    }

    public static void verifyTenantIsolated(String sql, String tenantColumn) {
        SqlTenantGuard.verifyTenantIsolated(sql, tenantColumn);
    }

    // -------------------------------------------------------------------------
    // 10. Bind Parameter Inliner Logger (Batch 2)
    // -------------------------------------------------------------------------

    public static String inlineBindParams(String sql, Object... params) {
        return SqlBindParamInliner.inline(sql, params);
    }

    public static String inlineBindParams(String sql, List<?> params) {
        return SqlBindParamInliner.inline(sql, params);
    }

    public static String inlineBindParamsLenient(String sql, List<?> params) {
        return SqlBindParamInliner.inlineLenient(sql, params);
    }

    // -------------------------------------------------------------------------
    // 11. DDL Diff Migration Generator (Batch 3)
    // -------------------------------------------------------------------------

    public static MigrationPlan diffTableDdl(TableSnapshot before, TableSnapshot after, DdlDialect dialect) {
        return SqlDdlDiffGenerator.diffTable(before, after, dialect);
    }

    public static MigrationPlan diffSchemaDdl(SchemaSnapshot before, SchemaSnapshot after, DdlDialect dialect) {
        return SqlDdlDiffGenerator.diffSchema(before, after, dialect);
    }

    // -------------------------------------------------------------------------
    // 12. Flyway Migration Version Sorter & Validator (Batch 3)
    // -------------------------------------------------------------------------

    public static MigrationFile parseFlywayMigration(String fileName) {
        return FlywayVersionSorter.parse(fileName);
    }

    public static List<MigrationFile> sortFlywayMigrations(List<String> fileNames) {
        return FlywayVersionSorter.sort(fileNames);
    }

    public static MigrationValidationReport validateFlywayMigrations(List<String> fileNames) {
        return FlywayVersionSorter.validate(fileNames);
    }

    public static MigrationValidationReport validateFlywayMigrations(List<String> fileNames, boolean checkSequentialGaps) {
        return FlywayVersionSorter.validate(fileNames, checkSequentialGaps);
    }

    // -------------------------------------------------------------------------
    // 13. Schema ERD Mermaid Exporter (Batch 3)
    // -------------------------------------------------------------------------

    public static String exportMermaidErd(ErdSchema schema) {
        return MermaidErdExporter.export(schema);
    }

    public static String exportMermaidErd(List<ErdTable> tables, List<ErdRelationship> relationships) {
        return MermaidErdExporter.export(tables, relationships);
    }

    // -------------------------------------------------------------------------
    // 14. Composite Index Selectivity Advisor (Batch 3)
    // -------------------------------------------------------------------------

    public static IndexRecommendation adviseIndex(QueryPattern pattern, List<ColumnStats> columnStats) {
        return SqlIndexSelectivityAdvisor.advise(pattern, columnStats);
    }

    public static IndexRecommendation adviseIndex(QueryPattern pattern, Map<String, ColumnStats> statsMap) {
        return SqlIndexSelectivityAdvisor.advise(pattern, statsMap);
    }

    // -------------------------------------------------------------------------
    // 15. EXPLAIN Plan Cost & Bottleneck Analyzer (Batch 3)
    // -------------------------------------------------------------------------

    public static ExplainAnalysisReport analyzeExplainPlan(String explainText) {
        return SqlExplainPlanAnalyzer.analyze(explainText);
    }

    public static ExplainAnalysisReport analyzeExplainPlan(String explainText, PlanDialect dialect) {
        return SqlExplainPlanAnalyzer.analyze(explainText, dialect);
    }

    public static ExplainAnalysisReport analyzeExplainPlan(
            String explainText,
            PlanDialect dialect,
            ExplainAnalyzerThresholds thresholds
    ) {
        return SqlExplainPlanAnalyzer.analyze(explainText, dialect, thresholds);
    }

    // -------------------------------------------------------------------------
    // 16. Wait-For-Graph Deadlock Detector (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.sql.deadlock.WaitForGraphDeadlockDetector newDeadlockDetector() {
        return new com.msp.sql.deadlock.WaitForGraphDeadlockDetector();
    }

    // -------------------------------------------------------------------------
    // 17. Optimistic Lock Version Helper (Batch 4)
    // -------------------------------------------------------------------------

    public static String buildOptimisticUpdateSql(String table, String idCol, String versionCol, List<String> cols) {
        return com.msp.sql.optlock.OptimisticLockHelper.buildVersionedUpdateSql(table, idCol, versionCol, cols);
    }

    // -------------------------------------------------------------------------
    // 18. Transactional Outbox Dispatcher (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.sql.outbox.OutboxDispatcher newOutboxDispatcher(int maxAttempts, java.time.Clock clock) {
        return new com.msp.sql.outbox.OutboxDispatcher(maxAttempts, clock);
    }

    // -------------------------------------------------------------------------
    // 19. Saga Compensation Ledger (Batch 4)
    // -------------------------------------------------------------------------

    public static com.msp.sql.saga.SagaCompensationLedger newSagaLedger() {
        return new com.msp.sql.saga.SagaCompensationLedger();
    }

    // -------------------------------------------------------------------------
    // 20. JDBC ResultSet / Map to Java Record Mapper (Batch 4)
    // -------------------------------------------------------------------------

    public static <T extends Record> T mapRowToRecord(Map<String, ?> row, Class<T> recordType) {
        return com.msp.sql.recordmapper.JdbcRecordMapper.mapRow(row, recordType);
    }

    // -------------------------------------------------------------------------
    // 21. JDBC Connection Leak Tracker (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.sql.leaktracker.ConnectionLeakTracker newConnectionLeakTracker(
            java.time.Clock clock, java.time.Duration threshold) {
        return new com.msp.sql.leaktracker.ConnectionLeakTracker(clock, threshold);
    }

    // -------------------------------------------------------------------------
    // 22. SQL Read/Write Primary-Replica Router (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.sql.rwrouter.ReadWriteSqlRouter newReadWriteRouter(String primary, List<String> replicas) {
        return new com.msp.sql.rwrouter.ReadWriteSqlRouter(primary, replicas);
    }

    // -------------------------------------------------------------------------
    // 23. JDBC Connection URL Parser (Batch 5)
    // -------------------------------------------------------------------------

    public static com.msp.sql.urlparser.JdbcUrlParser.ParsedJdbcUrl parseJdbcUrl(String jdbcUrl) {
        return com.msp.sql.urlparser.JdbcUrlParser.parse(jdbcUrl);
    }

    // -------------------------------------------------------------------------
    // 24. CSV/TSV COPY Bulk Stream Generator (Batch 5)
    // -------------------------------------------------------------------------

    public static String formatPostgresCopyRow(List<?> values) {
        return com.msp.sql.csvcopy.CsvCopyStreamGenerator.postgresText().formatRow(values);
    }

    // -------------------------------------------------------------------------
    // 25. SQL PIVOT / Crosstab Query Builder (Batch 5)
    // -------------------------------------------------------------------------

    public static String buildPivotCrosstabSql(
            String table, List<String> groupCols, String pivotCol, List<String> pivotVals,
            com.msp.sql.pivot.PivotCrosstabQueryBuilder.Aggregate agg, String valueCol) {
        return com.msp.sql.pivot.PivotCrosstabQueryBuilder.build(table, groupCols, pivotCol, pivotVals, agg, valueCol);
    }

    // -------------------------------------------------------------------------
    // 26. Temporal AS OF Query Builder (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.sql.temporal.TemporalAsOfQueryBuilder.TemporalQuery buildTemporalAsOf(
            String table, List<String> columns, java.time.Instant asOf,
            com.msp.sql.temporal.TemporalAsOfQueryBuilder.Dialect dialect) {
        return com.msp.sql.temporal.TemporalAsOfQueryBuilder.buildAsOf(table, columns, asOf, dialect, null, null);
    }

    // -------------------------------------------------------------------------
    // 27. Hierarchical Closure Table Helper (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.sql.closure.ClosureTableHelper newClosureTable() {
        return new com.msp.sql.closure.ClosureTableHelper();
    }

    // -------------------------------------------------------------------------
    // 28. Materialized Path Helper (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.sql.matpath.MaterializedPathHelper newMaterializedPathHelper() {
        return new com.msp.sql.matpath.MaterializedPathHelper();
    }

    // -------------------------------------------------------------------------
    // 29. Nested Set Model Calculator (Batch 6)
    // -------------------------------------------------------------------------

    public static Map<String, com.msp.sql.nestedset.NestedSetCalculator.NestedSetEntry> computeNestedSet(
            com.msp.sql.nestedset.NestedSetCalculator.TreeNode root) {
        return com.msp.sql.nestedset.NestedSetCalculator.compute(root);
    }

    // -------------------------------------------------------------------------
    // 30. Full-Text Boolean Query Builder (Batch 6)
    // -------------------------------------------------------------------------

    public static com.msp.sql.fulltext.FulltextBooleanQueryBuilder newFulltextQueryBuilder() {
        return new com.msp.sql.fulltext.FulltextBooleanQueryBuilder();
    }

    // -------------------------------------------------------------------------
    // 31. PostgreSQL tsquery Sanitizer Builder (Batch 7)
    // -------------------------------------------------------------------------

    public static String buildSafeTsQuery(
            String rawInput, com.msp.sql.tsquery.TsQuerySanitizerBuilder.JoinMode mode, boolean prefixMatch) {
        return com.msp.sql.tsquery.TsQuerySanitizerBuilder.buildTsQuery(rawInput, mode, prefixMatch);
    }

    // -------------------------------------------------------------------------
    // 32. RANGE Partition DDL Planner (Batch 7)
    // -------------------------------------------------------------------------

    public static List<com.msp.sql.partition.RangePartitionDdlPlanner.PartitionPlan> planMonthlyRangePartitions(
            String table, java.time.YearMonth startMonth, int months,
            com.msp.sql.partition.RangePartitionDdlPlanner.Dialect dialect) {
        return com.msp.sql.partition.RangePartitionDdlPlanner.planMonthly(table, startMonth, months, dialect);
    }

    // -------------------------------------------------------------------------
    // 33. Hash Shard Consistent Mapper (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.sql.hashshard.HashShardConsistentMapper newHashShardMapper(List<String> physicalNodes) {
        return new com.msp.sql.hashshard.HashShardConsistentMapper(physicalNodes);
    }

    // -------------------------------------------------------------------------
    // 34. CDC Row Diff Extractor (Batch 7)
    // -------------------------------------------------------------------------

    public static com.msp.sql.cdcdiff.CdcRowDiffExtractor.RowDiff extractCdcRowDiff(
            Map<String, ?> before, Map<String, ?> after, java.util.Set<String> ignoredColumns) {
        return com.msp.sql.cdcdiff.CdcRowDiffExtractor.diff(before, after, ignoredColumns);
    }

    // -------------------------------------------------------------------------
    // 35. Audit Trigger DDL Generator (Batch 7)
    // -------------------------------------------------------------------------

    public static String generateAuditTriggerDdl(
            String sourceTable, String auditTable, String pkColumn,
            com.msp.sql.audittrigger.AuditTriggerDdlGenerator.Dialect dialect) {
        return com.msp.sql.audittrigger.AuditTriggerDdlGenerator.generate(sourceTable, auditTable, pkColumn, dialect);
    }

    // -------------------------------------------------------------------------
    // 36–40. Batch 8 Expansion
    // -------------------------------------------------------------------------

    public static com.msp.sql.comment.SqlCommentStripperExtractor.StripResult stripSqlComments(String sql) {
        return com.msp.sql.comment.SqlCommentStripperExtractor.stripAndExtract(sql);
    }

    public static List<String> splitSqlScript(String script) {
        return com.msp.sql.splitter.SqlScriptStatementSplitter.split(script);
    }

    public static com.msp.sql.toposort.SqlTableDependencyTopoSort newTableDependencySorter() {
        return new com.msp.sql.toposort.SqlTableDependencyTopoSort();
    }

    public static com.msp.sql.seedgen.SqlSeedFixtureGenerator newSqlSeedGenerator(String tableName) {
        return new com.msp.sql.seedgen.SqlSeedFixtureGenerator(tableName);
    }

    public static String buildNullSafeEqualsSql(
            String leftExpr, String rightExpr, com.msp.sql.nullsafe.SqlNullSafePredicateBuilder.Dialect dialect) {
        return com.msp.sql.nullsafe.SqlNullSafePredicateBuilder.equalsNullSafe(leftExpr, rightExpr, dialect);
    }

    // -------------------------------------------------------------------------
    // 41–45. Batch 9 Expansion
    // -------------------------------------------------------------------------

    public static String encodeCompositeCursor(Map<String, String> keys) {
        return com.msp.sql.compcursor.CompositeKeyCursorCodec.encode(keys);
    }

    public static com.msp.sql.timeoutbudget.QueryTimeoutBudgetTracker newQueryTimeoutBudget(
            java.time.Instant deadline, java.time.Duration margin, int maxSeconds, java.time.Clock clock) {
        return new com.msp.sql.timeoutbudget.QueryTimeoutBudgetTracker(deadline, margin, maxSeconds, clock);
    }

    public static com.msp.sql.dynproj.DynamicProjectionSelector newDynamicProjection(
            Map<String, String> fieldToColumn, List<String> defaultFields) {
        return new com.msp.sql.dynproj.DynamicProjectionSelector(fieldToColumn, defaultFields);
    }

    public static String buildGroupByRollup(List<String> columns) {
        return com.msp.sql.rollupcube.AggregateRollupCubeBuilder.rollup(columns);
    }

    public static com.msp.sql.mergeinto.AnsiMergeIntoBuilder newAnsiMergeInto(String targetTable, String alias) {
        return new com.msp.sql.mergeinto.AnsiMergeIntoBuilder(targetTable, alias);
    }

    // -------------------------------------------------------------------------
    // 46–50. Batch 10 Expansion (Final — 50 Modules Complete)
    // -------------------------------------------------------------------------

    public static String insertWithReturningClause(
            com.msp.sql.returning.SqlReturningClauseHelper.Dialect dialect,
            String table, List<String> columns, List<String> returnColumns) {
        return com.msp.sql.returning.SqlReturningClauseHelper.insertWithReturning(dialect, table, columns, returnColumns);
    }

    public static long advisoryLockKey64(String lockName) {
        return com.msp.sql.advlock.SqlAdvisoryLockKeyHasher.toLockKey64(lockName);
    }

    public static com.msp.sql.procbuilder.StoredProcCallBuilder newStoredProcCall(
            String qualifiedName, boolean hasReturnValue) {
        return new com.msp.sql.procbuilder.StoredProcCallBuilder(qualifiedName, hasReturnValue);
    }

    public static com.msp.sql.rowdiff.SqlResultRowDiffComparator.ParityReport compareSqlResultRows(
            List<Map<String, Object>> baselineRows, List<Map<String, Object>> candidateRows, String keyColumn) {
        return com.msp.sql.rowdiff.SqlResultRowDiffComparator.compare(baselineRows, candidateRows, keyColumn);
    }

    public static com.msp.sql.slowdigest.SlowQueryDigestAggregator newSlowQueryDigest() {
        return new com.msp.sql.slowdigest.SlowQueryDigestAggregator();
    }
}
