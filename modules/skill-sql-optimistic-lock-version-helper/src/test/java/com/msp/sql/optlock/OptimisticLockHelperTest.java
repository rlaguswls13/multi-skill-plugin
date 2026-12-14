package com.msp.sql.optlock;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class OptimisticLockHelperTest {

    @Test
    void buildsSafeVersionedUpdateStatement() {
        String sql = OptimisticLockHelper.buildVersionedUpdateSql(
                "accounts", "id", "version", List.of("balance", "updated_at"));
        assertEquals("UPDATE accounts SET balance = ?, updated_at = ?, version = version + 1 WHERE id = ? AND version = ?", sql);
    }

    @Test
    void verifyUpdatedRowsThrowsOnZeroAffected() {
        assertDoesNotThrow(() -> OptimisticLockHelper.verifyUpdatedRows(1, "acc-1", 3L));
        var ex = assertThrows(OptimisticLockHelper.OptimisticLockConflictException.class,
                () -> OptimisticLockHelper.verifyUpdatedRows(0, "acc-1", 3L));
        assertEquals("acc-1", ex.entityId());
        assertEquals(3L, ex.expectedVersion());
    }

    @Test
    void retriesOnConflictUntilSuccess() {
        AtomicInteger attempts = new AtomicInteger();
        String result = OptimisticLockHelper.executeWithRetry(4, () -> {
            if (attempts.incrementAndGet() < 3) {
                throw new OptimisticLockHelper.OptimisticLockConflictException("ord-1", attempts.get());
            }
            return "COMMITTED";
        });
        assertEquals("COMMITTED", result);
        assertEquals(3, attempts.get());
    }

    @Test
    void rethrowsConflictWhenRetriesExhausted() {
        assertThrows(OptimisticLockHelper.OptimisticLockConflictException.class,
                () -> OptimisticLockHelper.executeWithRetry(2, () -> {
                    throw new OptimisticLockHelper.OptimisticLockConflictException("ord-9", 1L);
                }));
    }

    @Test
    void rejectsSqlInjectionInIdentifiers() {
        assertThrows(IllegalArgumentException.class, () ->
                OptimisticLockHelper.buildVersionedUpdateSql("users; DROP TABLE x", "id", "ver", List.of("name")));
    }
}
