package com.msp.starter.sqlquery;

import com.msp.sql.batchinsert.InsertChunk;
import com.msp.sql.batchinsert.SqlBatchInsertChunker;
import com.msp.sql.fingerprint.SqlFingerprint;
import com.msp.sql.fingerprint.SqlFingerprintNormalizer;
import com.msp.sql.likeescape.LikePattern;
import com.msp.sql.likeescape.SqlLikeWildcardEscaper;
import com.msp.sql.orderbyguard.OrderByWhitelistGuard;
import com.msp.sql.paging.PagedQuery;
import com.msp.sql.paging.SqlDialect;
import com.msp.sql.paging.SqlPaginationRewriter;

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
}
