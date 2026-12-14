package com.msp.sql.rwrouter;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReadWriteSqlRouterTest {

    @Test
    void routesSelectRoundRobinToReplicas() {
        var router = new ReadWriteSqlRouter("db-primary", List.of("db-ro-1", "db-ro-2"));
        var d1 = router.route("SELECT * FROM users WHERE id = 1", false, false);
        var d2 = router.route("  /* trace=1 */ SELECT count(*) FROM orders", false, false);
        assertEquals(ReadWriteSqlRouter.TargetRole.REPLICA, d1.role());
        assertEquals("db-ro-1", d1.datasourceName());
        assertEquals("db-ro-2", d2.datasourceName());
    }

    @Test
    void routesWritesLocksAndHintsToPrimary() {
        var router = new ReadWriteSqlRouter("db-primary", List.of("db-ro-1"));
        assertEquals(ReadWriteSqlRouter.TargetRole.PRIMARY, router.route("UPDATE users SET a=1", false, false).role());
        assertEquals(ReadWriteSqlRouter.TargetRole.PRIMARY, router.route("SELECT * FROM t FOR UPDATE", false, false).role());
        assertEquals(ReadWriteSqlRouter.TargetRole.PRIMARY, router.route("/*+ PRIMARY */ SELECT 1", false, false).role());
        assertEquals(ReadWriteSqlRouter.TargetRole.PRIMARY, router.route("SELECT 1", true, false).role());
    }

    @Test
    void fallsBackToPrimaryWhenNoReplicas() {
        var router = new ReadWriteSqlRouter("db-primary", List.of());
        var d = router.route("SELECT 1", false, false);
        assertEquals(ReadWriteSqlRouter.TargetRole.PRIMARY, d.role());
        assertEquals("db-primary", d.datasourceName());
    }
}
