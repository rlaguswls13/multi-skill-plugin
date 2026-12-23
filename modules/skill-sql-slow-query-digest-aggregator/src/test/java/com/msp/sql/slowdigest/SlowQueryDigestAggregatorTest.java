package com.msp.sql.slowdigest;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SlowQueryDigestAggregatorTest {

    @Test
    void normalizesLiteralsAndAggregatesCountsAndP95() {
        var agg = new SlowQueryDigestAggregator();
        for (int i = 1; i <= 20; i++) {
            agg.record("SELECT * FROM users WHERE id = " + i + " AND name = 'u" + i + "'", i * 10L);
        }
        var top = agg.topByTotalTime(5);
        assertEquals(1, top.size());
        assertEquals(20L, top.get(0).count());
        assertEquals(200L, top.get(0).maxMillis());
        assertEquals(190L, top.get(0).p95Millis());
    }

    @Test
    void ranksDistinctFingerprintsByTotalTimeDescending() {
        var agg = new SlowQueryDigestAggregator();
        agg.record("SELECT 1", 50);
        agg.record("SELECT * FROM orders WHERE id = 1", 500);
        agg.record("SELECT * FROM orders WHERE id = 2", 400);
        var top = agg.topByTotalTime(1);
        assertTrue(top.get(0).fingerprint().contains("orders"));
        assertEquals(900L, top.get(0).totalMillis());
    }

    @Test
    void fingerprintsCaseInsensitively() {
        assertEquals(
                SlowQueryDigestAggregator.fingerprint("SELECT a FROM t WHERE x = 1"),
                SlowQueryDigestAggregator.fingerprint("select a from t where x = 999"));
    }
}
