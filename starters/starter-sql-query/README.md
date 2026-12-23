# 🗄️ starter-sql-query

> **SQL & Relational Query Starter Bundle — Query Safety, Pagination, Dialect Translation, Multi-Tenant Isolation, Schema DDL Diff, Flyway Sorting, Mermaid ERD, Index Advisor & EXPLAIN Analyzer**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose relational SQL, schema evolution & query safety modules behind the unified `SqlQueryKit` facade.

## Included Modules
### Batch 1 (Core Query Safety & Pagination)
- `skill-sql-limit-offset-dialect-rewriter` — Dialect-aware SQL pagination rewriter (`MYSQL`, `POSTGRES`, `ANSI`, `ORACLE_12C`, `MSSQL` with top-level `ORDER BY` guard & parameterized bind order)
- `skill-sql-batch-insert-chunker` — Multi-row `INSERT INTO ... VALUES (?, ?), ...` chunker respecting `maxBatchSize` and JDBC bind parameter ceilings (`65,535` / `2,100` / `999`)
- `skill-sql-query-fingerprint-normalizer` — Canonical SQL fingerprint normalizer (comment stripping, literal/number folding, `IN (?+)` collapsing, SHA-256 fingerprint ID)
- `skill-sql-order-by-whitelist-guard` — Whitelist-enforced dynamic `ORDER BY` builder (`ASC`/`DESC`, `NULLS FIRST`/`LAST`, alias mapping, SQL injection rejection)
- `skill-sql-like-wildcard-escaper` — Safe SQL `LIKE` wildcard escaper (`%`, `_`, `[`, escape char) with `startsWith` / `endsWith` / `contains` and configurable `ESCAPE` clause

### Batch 2 (Dialect Translation, Bulk Update, Soft-Delete, Multi-Tenant & Debug Logging)
- `skill-sql-dialect-translator-lite` — Lightweight SQL dialect translator (`IFNULL`/`NVL`/`COALESCE`/`ISNULL`, `NOW()`/`CURRENT_TIMESTAMP`/`SYSDATE`/`GETDATE()`, `` ` ``/`"`/`[]` quotes, `AUTO_INCREMENT`/`SERIAL`/`IDENTITY`) across MySQL, PostgreSQL, Oracle, and MSSQL
- `skill-sql-bulk-update-case-builder` — Single-query parameterized `UPDATE ... SET col = CASE id WHEN ? THEN ? ... END WHERE id IN (?, ...)` bulk updater with partial-column `ELSE col` support
- `skill-sql-soft-delete-filter-injector` — Safe `deleted_at IS NULL` predicate injector for `SELECT`/`UPDATE` handling `WHERE` (`OR` parenthesization), `GROUP BY`, `ORDER BY`, `LIMIT`, and table aliases
- `skill-sql-tenant-id-predicate-injector` — Multi-tenant `tenant_id = ?` predicate injector & verifier (`verifyTenantIsolated`) for `SELECT`/`UPDATE`/`DELETE` with exact 1-based JDBC bind index calculation
- `skill-sql-bind-param-inliner-logger` — Debugging-only `PreparedStatement` `?` parameter inliner formatting strings (quote-escaped), numbers, booleans, `LocalDate`/`Instant`, `byte[]`, and `null` without corrupting `?` inside string literals/comments

### Batch 3 (Schema Evolution, ERD Documentation, Composite Indexing & EXPLAIN Analysis)
- `skill-sql-ddl-diff-migration-generator` — Compares two table/schema snapshots (`TableSnapshot` / `SchemaSnapshot`) and generates deterministic PostgreSQL/MySQL `CREATE`/`DROP`/`ALTER TABLE` DDL migration statements
- `skill-sql-flyway-version-sorter` — Flyway-style migration filename parser (`V<ver>__<desc>.sql`, `R__<desc>.sql`, `U<ver>__<desc>.sql`), numeric/semantic version sorter, and duplicate/gap/orphan-undo validator
- `skill-sql-schema-erd-mermaid-exporter` — Converts table/column/FK metadata into valid Mermaid `erDiagram` syntax with `PK`/`FK`/`UK` markers, sanitized column types, comments, and crow's-foot cardinality
- `skill-sql-index-selectivity-advisor` — Recommends composite B-Tree index key order & covering `INCLUDE` columns from `WHERE`/`JOIN`/`ORDER BY`/`SELECT` patterns and column selectivity statistics (ESR rule)
- `skill-sql-explain-plan-cost-analyzer` — Parses MySQL (tabular & `\G`) and PostgreSQL `EXPLAIN [ANALYZE]` text plans to detect full table scans (`Seq Scan` / `type=ALL`), filesorts, temporary tables, disk sort spills, high cost/rows, and row estimation drift

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-sql-query:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-sql-query:2.0.0'
}
```

## Quick Start (`SqlQueryKit`)
```java
import com.msp.sql.batchinsert.InsertChunk;
import com.msp.sql.fingerprint.SqlFingerprint;
import com.msp.sql.likeescape.LikePattern;
import com.msp.sql.orderbyguard.OrderByWhitelistGuard;
import com.msp.sql.orderbyguard.SortSpec;
import com.msp.sql.paging.PagedQuery;
import com.msp.sql.paging.SqlDialect;
import com.msp.starter.sqlquery.SqlQueryKit;

import java.util.List;

// 1. Dialect-Aware Pagination Rewriter
String pgSql = SqlQueryKit.paginate(
        "SELECT id, name FROM users ORDER BY id DESC", SqlDialect.POSTGRES, 20, 40);
PagedQuery oraclePaged = SqlQueryKit.paginateParameterized(
        "SELECT id, name FROM users ORDER BY id DESC", SqlDialect.ORACLE_12C, 20, 40);
// oraclePaged.parameters() -> [40L, 20L] (OFFSET first, FETCH NEXT second)

// 2. Multi-Row Batch Insert Chunker (respecting MSSQL 2,100 bind param limit)
List<InsertChunk> chunks = SqlQueryKit.chunkBatchInsert(
        "events",
        List.of("id", "type", "payload"),
        rows,
        1000,
        2100);

// 3. SQL Query Fingerprint Normalizer & SHA-256 ID
SqlFingerprint fp = SqlQueryKit.fingerprintSql(
        "/* trace=1 */ SELECT * FROM orders WHERE id IN (10, 20, 30) AND status = 'PAID'");
// fp.normalizedSql() -> "select * from orders where id in (?+) and status = ?"
// fp.shortId()       -> 16-char deterministic hex ID

// 4. Whitelist-Guarded Dynamic ORDER BY
OrderByWhitelistGuard guard = SqlQueryKit.orderByGuard()
        .allow("createdAt", "o.created_at")
        .allow("amount", "o.total_amount")
        .defaultOrder(SortSpec.desc("createdAt"))
        .build();
String orderBy = guard.parseAndBuild("-amount, createdAt:asc");
// "ORDER BY o.total_amount DESC, o.created_at ASC"

// 5. Safe SQL LIKE Wildcard Escaper
LikePattern like = SqlQueryKit.likeContains("50%_discount[vip]", '!');
// like.pattern()               -> "%50!%!_discount![vip]%"
// like.toSqlPredicate("title") -> "title LIKE ? ESCAPE '!'"

// 6. Lightweight SQL Dialect Translator (Batch 2)
String pg = SqlQueryKit.translateDialect(
        "SELECT `id`, IFNULL(`name`, 'anon'), NOW() FROM `users`",
        TargetDialect.POSTGRES);
// -> SELECT "id", COALESCE("name", 'anon'), CURRENT_TIMESTAMP FROM "users"

// 7. Single-Query Bulk UPDATE CASE Builder (Batch 2)
BulkUpdateQuery bulk = SqlQueryKit.bulkUpdateForTable("products", "id")
        .columns("price", "stock")
        .row(101L, Map.of("price", 1500, "stock", 20))
        .row(102L, Map.of("price", 2500))
        .build();

// 8. Soft-Delete Filter Injector (Batch 2)
String activeOnly = SqlQueryKit.injectSoftDelete(
        "SELECT u.id FROM users u WHERE u.role = 'ADMIN' OR u.role = 'OPS' ORDER BY u.id", "u");
// -> "... WHERE (u.role = 'ADMIN' OR u.role = 'OPS') AND u.deleted_at IS NULL ORDER BY u.id"

// 9. Multi-Tenant Predicate Injector & Verifier (Batch 2)
TenantGuardedQuery guarded = SqlQueryKit.injectTenantGuard(
        "DELETE FROM sessions WHERE expired_at < ?");
SqlQueryKit.verifyTenantIsolated(guarded.sql());
// guarded.sql() -> "DELETE FROM sessions WHERE expired_at < ? AND tenant_id = ?"
// guarded.tenantBindIndex() -> 2

// 10. Bind Parameter Inliner Logger — Debugging Only (Batch 2)
String debugSql = SqlQueryKit.inlineBindParams(
        "SELECT * FROM orders WHERE note = 'why?' AND customer = ? AND paid = ? AND date = ?",
        "O'Brien", true, LocalDate.of(2026, 4, 8));
// -> "SELECT * FROM orders WHERE note = 'why?' AND customer = 'O''Brien' AND paid = TRUE AND date = '2026-04-08'"

// 11. DDL Diff Migration Generator (Batch 3)
MigrationPlan plan = SqlQueryKit.diffTableDdl(beforeTable, afterTable, DdlDialect.POSTGRES);
// plan.toSqlScript() -> ALTER TABLE "orders" ADD COLUMN ...; CREATE INDEX ...;

// 12. Flyway Migration Version Sorter & Validator (Batch 3)
List<MigrationFile> sorted = SqlQueryKit.sortFlywayMigrations(
        List.of("V1_10__indexes.sql", "V1_2__orders.sql", "V1__init.sql", "R__views.sql"));
MigrationValidationReport validation = SqlQueryKit.validateFlywayMigrations(fileNames);

// 13. Schema ERD Mermaid Exporter (Batch 3)
String erd = SqlQueryKit.exportMermaidErd(schema);
// -> erDiagram\n    users { BIGINT id PK ... }\n    users ||--o{ orders : "places"

// 14. Composite Index Selectivity Advisor (Batch 3)
IndexRecommendation idx = SqlQueryKit.adviseIndex(
        QueryPattern.forTable("orders").whereEq("status").whereEq("tenant_id").whereRange("created_at").select("id", "amount").build(),
        List.of(ColumnStats.of("status", 5, 1_000_000), ColumnStats.of("tenant_id", 2_000, 1_000_000)));
// idx.createIndexDdl() -> "CREATE INDEX idx_orders_tenant_id_status_created_at ON orders (tenant_id, status, created_at) INCLUDE (id, amount);"

// 15. EXPLAIN Plan Cost & Bottleneck Analyzer (Batch 3)
ExplainAnalysisReport report = SqlQueryKit.analyzeExplainPlan(pgOrMysqlExplainOutput);
// report.hasCriticalFindings(), report.findings() -> Seq Scan / ALL, Using filesort, Using temporary, disk spill, row drift
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
# Batch 1
.\gradlew.bat :modules:skill-sql-limit-offset-dialect-rewriter:jar
.\gradlew.bat :modules:skill-sql-batch-insert-chunker:jar
.\gradlew.bat :modules:skill-sql-query-fingerprint-normalizer:jar
.\gradlew.bat :modules:skill-sql-order-by-whitelist-guard:jar
.\gradlew.bat :modules:skill-sql-like-wildcard-escaper:jar

# Batch 2
.\gradlew.bat :modules:skill-sql-dialect-translator-lite:jar
.\gradlew.bat :modules:skill-sql-bulk-update-case-builder:jar
.\gradlew.bat :modules:skill-sql-soft-delete-filter-injector:jar
.\gradlew.bat :modules:skill-sql-tenant-id-predicate-injector:jar
.\gradlew.bat :modules:skill-sql-bind-param-inliner-logger:jar

# Batch 3
.\gradlew.bat :modules:skill-sql-ddl-diff-migration-generator:jar
.\gradlew.bat :modules:skill-sql-flyway-version-sorter:jar
.\gradlew.bat :modules:skill-sql-schema-erd-mermaid-exporter:jar
.\gradlew.bat :modules:skill-sql-index-selectivity-advisor:jar
.\gradlew.bat :modules:skill-sql-explain-plan-cost-analyzer:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-sql-deadlock-graph-detector` (`com.msp.sql.deadlock`) — Transaction Wait-For-Graph deadlock cycle detector & victim selector
- `skill-sql-optimistic-lock-version-helper` (`com.msp.sql.optlock`) — Optimistic lock SQL builder, conflict guard & CAS retry helper
- `skill-sql-outbox-pattern-dispatcher` (`com.msp.sql.outbox`) — Transactional Outbox state machine & batch dispatcher
- `skill-sql-saga-compensation-ledger` (`com.msp.sql.saga`) — Distributed Saga ledger & reverse-order compensation orchestrator
- `skill-sql-jdbc-resultset-record-mapper` (`com.msp.sql.recordmapper`) — Java 21 Record mapper from snake_case/camelCase JDBC rows


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-sql-jdbc-connection-leak-tracker` | `ConnectionLeakTracker` | JDBC 커넥션 대여/반납 스택트레이스 누수 감지기 |
| 22 | `skill-sql-jdbc-read-write-router` | `ReadWriteSqlRouter` | SQL Read/Write Primary-Replica 자동 라우터 |
| 23 | `skill-sql-connection-url-parser` | `JdbcUrlParser` | 다중 벤더 JDBC 커넥션 URL 파서 |
| 24 | `skill-sql-csv-copy-stream-generator` | `CsvCopyStreamGenerator` | PostgreSQL COPY / RFC 4180 CSV 대량 적재 스트림 생성기 |
| 25 | `skill-sql-pivot-crosstab-query-builder` | `PivotCrosstabQueryBuilder` | ANSI SQL 조건부 집계 PIVOT/Crosstab 쿼리 빌더 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-sql-temporal-as-of-query-builder`: SQL:2011 `FOR SYSTEM_TIME AS OF` 및 유효기간 범위 쿼리 빌더 (`SqlQueryKit.buildTemporalAsOf()`)
- `skill-sql-hierarchical-closure-table`: 계층형 Closure Table 조상/자손 경로 관리 및 SQL 생성기 (`SqlQueryKit.newClosureTable()`)
- `skill-sql-materialized-path-helper`: Materialized Path 경로 빌더·서브트리 LIKE·리페어런트 헬퍼 (`SqlQueryKit.newMaterializedPathHelper()`)
- `skill-sql-nested-set-model-calculator`: Nested Set(MPTT) `lft`/`rgt` 계산기 및 무결성 검증기 (`SqlQueryKit.computeNestedSet()`)
- `skill-sql-fulltext-boolean-query-builder`: PostgreSQL/MySQL/SQLite FTS5 풀텍스트 불리언 쿼리 빌더 (`SqlQueryKit.newFulltextQueryBuilder()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-sql-tsquery-sanitizer-builder`: `SqlQueryKit.buildSafeTsQuery(...)` — PostgreSQL `to_tsquery` 안전 토큰 변환·이스케이퍼
- `skill-sql-range-partition-ddl-planner`: `SqlQueryKit.planMonthlyRangePartitions(...)` — 월별/일별 RANGE 파티션 DDL 자동 생성·보관주기 계산기
- `skill-sql-hash-shard-consistent-mapper`: `SqlQueryKit.newHashShardMapper(nodes)` — 논리 샤드(1024개) → 물리 DB 노드 매핑 라우터
- `skill-sql-cdc-row-diff-extractor`: `SqlQueryKit.extractCdcRowDiff(...)` — Before/After Row 맵 비교 및 변경 컬럼(CDC) 추출기
- `skill-sql-audit-trigger-ddl-generator`: `SqlQueryKit.generateAuditTriggerDdl(...)` — 테이블 변경 이력 감사 트리거 DDL 방언별 생성기


## Batch 8 Expansion (Modules #36–#40)
- `skill-sql-comment-stripper-extractor`: `SqlQueryKit.stripSqlComments(...)` — SQL 주석 제거 및 옵티마이저 힌트(`/*+ ... */`) 추출기
- `skill-sql-script-statement-splitter`: `SqlQueryKit.splitSqlScript(...)` — 문자열/`$$`/`DELIMITER` 인식 SQL 스크립트 분할기
- `skill-sql-table-dependency-toposort`: `SqlQueryKit.newTableDependencySorter()` — FK 의존성 기반 테이블 CREATE/DROP 위상정렬기
- `skill-sql-data-seed-fixture-generator`: `SqlQueryKit.newSqlSeedGenerator(...)` — 테이블 스키마 기반 INSERT 시드 픽스처 SQL 생성기
- `skill-sql-null-safe-predicate-builder`: `SqlQueryKit.buildNullSafeEqualsSql(...)` — DB 방언별 NULL 안전 비교(`IS NOT DISTINCT FROM` / `<=>` / `IS`) 빌더

## Batch 9 Expansion (Modules #41–#45)
- `skill-sql-composite-key-cursor-codec`: `SqlQueryKit.encodeCompositeCursor(...)` — 다중 컬럼 키셋 커서 Base64URL 코덱 및 튜플 비교 빌더
- `skill-sql-query-timeout-budget-tracker`: `SqlQueryKit.newQueryTimeoutBudget(...)` — 요청 데드라인 기반 JDBC QueryTimeout 자동 계산기
- `skill-sql-dynamic-projection-selector`: `SqlQueryKit.newDynamicProjection(...)` — 허용 DTO 필드 화이트리스트 동적 SELECT 프로젝터
- `skill-sql-aggregate-rollup-cube-builder`: `SqlQueryKit.buildGroupByRollup(...)` — `GROUP BY ROLLUP`/`CUBE`/`GROUPING SETS` 빌더
- `skill-sql-merge-into-ansi-builder`: `SqlQueryKit.newAnsiMergeInto(...)` — ANSI SQL `MERGE INTO` (PostgreSQL 15+/Oracle/MSSQL) 빌더

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-sql-returning-output-clause-helper`: `SqlQueryKit.insertWithReturningClause(...)` — 방언별 `RETURNING`/`OUTPUT INSERTED.*` 절 빌더
- `skill-sql-advisory-lock-key-hasher`: `SqlQueryKit.advisoryLockKey64(name)` — DB Advisory Lock 64-bit / 듀얼 32-bit 키 해셔
- `skill-sql-stored-proc-call-builder`: `SqlQueryKit.newStoredProcCall(...)` — JDBC `{call ...}` IN/OUT/INOUT 파라미터 바인딩 빌더
- `skill-sql-result-row-diff-comparator`: `SqlQueryKit.compareSqlResultRows(...)` — A/B 마이그레이션 쿼리 결과셋 행 단위 정합성 비교기
- `skill-sql-slow-query-digest-aggregator`: `SqlQueryKit.newSlowQueryDigest()` — 슬로우 쿼리 핑거프린트 정규화 및 P95/총시간 집계기
