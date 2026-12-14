package com.msp.sql.optlock;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Optimistic locking SQL builder, affected-row conflict verifier, and CAS retry helper (Pure Java 21).
 */
public final class OptimisticLockHelper {

    private static final Pattern SAFE_IDENT = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]*$");

    public static final class OptimisticLockConflictException extends RuntimeException {
        private final String entityId;
        private final long expectedVersion;

        public OptimisticLockConflictException(String entityId, long expectedVersion) {
            super("Optimistic lock conflict for entity=" + entityId + " at expected version=" + expectedVersion);
            this.entityId = entityId;
            this.expectedVersion = expectedVersion;
        }

        public String entityId() { return entityId; }
        public long expectedVersion() { return expectedVersion; }
    }

    private OptimisticLockHelper() {
    }

    public static String buildVersionedUpdateSql(String table, String idColumn, String versionColumn,
                                                 List<String> updateColumns) {
        validateIdent(table);
        validateIdent(idColumn);
        validateIdent(versionColumn);
        Objects.requireNonNull(updateColumns, "updateColumns");
        if (updateColumns.isEmpty()) throw new IllegalArgumentException("updateColumns must not be empty");

        StringBuilder sb = new StringBuilder("UPDATE ").append(table).append(" SET ");
        for (int i = 0; i < updateColumns.size(); i++) {
            String col = validateIdent(updateColumns.get(i));
            if (i > 0) sb.append(", ");
            sb.append(col).append(" = ?");
        }
        sb.append(", ").append(versionColumn).append(" = ").append(versionColumn).append(" + 1");
        sb.append(" WHERE ").append(idColumn).append(" = ? AND ").append(versionColumn).append(" = ?");
        return sb.toString();
    }

    public static void verifyUpdatedRows(int affectedRows, String entityId, long expectedVersion) {
        if (affectedRows == 0) {
            throw new OptimisticLockConflictException(entityId, expectedVersion);
        }
    }

    public static <T> T executeWithRetry(int maxAttempts, Supplier<T> action) {
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be >= 1");
        Objects.requireNonNull(action, "action");
        OptimisticLockConflictException last = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return action.get();
            } catch (OptimisticLockConflictException conflict) {
                last = conflict;
            }
        }
        throw last;
    }

    private static String validateIdent(String ident) {
        if (ident == null || !SAFE_IDENT.matcher(ident).matches()) {
            throw new IllegalArgumentException("Unsafe SQL identifier: " + ident);
        }
        return ident;
    }
}
