# 🗄️ starter-sql-query

> **SQL & Relational Query Starter Bundle — Dialect Pagination Rewriter, Multi-Row Batch Insert Chunker, SQL Query Fingerprint Normalizer, Whitelist ORDER BY Guard, and LIKE Wildcard Escaper**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose relational SQL & query safety modules behind the unified `SqlQueryKit` facade.

## Included Modules
- `skill-sql-limit-offset-dialect-rewriter` — Dialect-aware SQL pagination rewriter (`MYSQL`, `POSTGRES`, `ANSI`, `ORACLE_12C`, `MSSQL` with top-level `ORDER BY` guard & parameterized bind order)
- `skill-sql-batch-insert-chunker` — Multi-row `INSERT INTO ... VALUES (?, ?), ...` chunker respecting `maxBatchSize` and JDBC bind parameter ceilings (`65,535` / `2,100` / `999`)
- `skill-sql-query-fingerprint-normalizer` — Canonical SQL fingerprint normalizer (comment stripping, literal/number folding, `IN (?+)` collapsing, SHA-256 fingerprint ID)
- `skill-sql-order-by-whitelist-guard` — Whitelist-enforced dynamic `ORDER BY` builder (`ASC`/`DESC`, `NULLS FIRST`/`LAST`, alias mapping, SQL injection rejection)
- `skill-sql-like-wildcard-escaper` — Safe SQL `LIKE` wildcard escaper (`%`, `_`, `[`, escape char) with `startsWith` / `endsWith` / `contains` and configurable `ESCAPE` clause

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
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-sql-limit-offset-dialect-rewriter:jar
.\gradlew.bat :modules:skill-sql-batch-insert-chunker:jar
.\gradlew.bat :modules:skill-sql-query-fingerprint-normalizer:jar
.\gradlew.bat :modules:skill-sql-order-by-whitelist-guard:jar
.\gradlew.bat :modules:skill-sql-like-wildcard-escaper:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
