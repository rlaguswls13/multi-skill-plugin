package com.msp.sql.advlock;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SqlAdvisoryLockKeyHasherTest {

    @Test
    void computesDeterministic64BitKey() {
        long k1 = SqlAdvisoryLockKeyHasher.toLockKey64("billing:settlement:2026-12");
        long k2 = SqlAdvisoryLockKeyHasher.toLockKey64("billing:settlement:2026-12");
        long k3 = SqlAdvisoryLockKeyHasher.toLockKey64("billing:settlement:2026-11");
        assertEquals(k1, k2);
        assertNotEquals(k1, k3);
    }

    @Test
    void computesDualKeySharingNamespaceClassId() {
        var d1 = SqlAdvisoryLockKeyHasher.toDualLockKey("tenant-job", "job-1");
        var d2 = SqlAdvisoryLockKeyHasher.toDualLockKey("tenant-job", "job-2");
        assertEquals(d1.classId(), d2.classId());
        assertNotEquals(d1.objectId(), d2.objectId());
    }

    @Test
    void rejectsBlankLockName() {
        assertThrows(IllegalArgumentException.class, () -> SqlAdvisoryLockKeyHasher.toLockKey64("  "));
    }
}
