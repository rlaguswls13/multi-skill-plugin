package com.msp.cache.s3fifo;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class S3FifoCacheTest {

    @Test
    void testCapacitySplitAndBasicPutGet() {
        S3FifoCache<String, Integer> cache = new S3FifoCache<>(100);
        assertEquals(100, cache.capacity());
        assertEquals(10, cache.smallCapacity());
        assertEquals(90, cache.mainCapacity());
        assertEquals(90, cache.ghostCapacity());

        cache.put("a", 1);
        cache.put("b", 2);

        assertEquals(Optional.of(1), cache.get("a"));
        assertEquals(Optional.of(2), cache.get("b"));
        assertEquals(Optional.empty(), cache.get("missing"));

        S3FifoCacheStats stats = cache.stats();
        assertEquals(2, stats.hits());
        assertEquals(1, stats.misses());
        assertEquals(2, stats.size());
        assertEquals(2.0 / 3.0, stats.hitRate(), 1e-9);
    }

    @Test
    void testScanResistanceProtectsHotMainEntries() {
        S3FifoCache<String, String> cache = new S3FifoCache<>(20); // small=2, main=18

        // Insert 10 hot keys and access them so they promote from small -> main
        for (int i = 0; i < 10; i++) {
            String key = "hot-" + i;
            cache.put(key, "val-" + i);
            cache.get(key); // freq -> 1
            cache.get(key); // freq -> 2
        }
        // Push two filler keys to flush remaining hot keys out of small into main
        cache.put("flush-1", "f1");
        cache.put("flush-2", "f2");

        // Now perform a massive one-hit sequential scan of 500 keys
        for (int i = 0; i < 500; i++) {
            cache.put("scan-" + i, "s-" + i);
        }

        // All 10 hot keys should still survive in the main queue!
        int survived = 0;
        for (int i = 0; i < 10; i++) {
            if (cache.containsKey("hot-" + i)) {
                survived++;
            }
        }
        assertEquals(10, survived, "Hot entries in main queue should resist one-hit sequential scans");
        assertTrue(cache.stats().evictions() >= 490);
        assertTrue(cache.size() <= 20);
    }

    @Test
    void testGhostQueuePromotesReaccessedEvictedKeyDirectlyToMain() {
        S3FifoCache<String, String> cache = new S3FifoCache<>(10); // small=1, main=9

        cache.put("k1", "v1"); // enters small
        cache.put("k2", "v2"); // k1 evicted from small -> ghost queue

        assertFalse(cache.containsKey("k1"));
        assertEquals(1, cache.stats().ghostSize());

        // Re-inserting k1 hits ghost queue and enters main directly
        cache.put("k1", "v1-reloaded");
        S3FifoCacheStats stats = cache.stats();
        assertEquals(1, stats.ghostHits());
        assertEquals(1, stats.mainSize());
        assertEquals(Optional.of("v1-reloaded"), cache.get("k1"));
    }

    @Test
    void testInvalidateAndUpdateExistingKey() {
        S3FifoCache<String, Integer> cache = new S3FifoCache<>(10);
        cache.put("x", 10);
        cache.put("x", 20);
        assertEquals(Optional.of(20), cache.get("x"));
        assertEquals(1, cache.size());

        assertTrue(cache.invalidate("x"));
        assertFalse(cache.invalidate("x"));
        assertEquals(0, cache.size());
        assertEquals(Optional.empty(), cache.get("x"));
    }

    @Test
    void testCapacityOneEdgeCase() {
        S3FifoCache<String, String> cache = new S3FifoCache<>(1);
        assertEquals(0, cache.smallCapacity());
        assertEquals(1, cache.mainCapacity());

        cache.put("a", "1");
        assertEquals(Optional.of("1"), cache.get("a"));
        cache.put("b", "2");
        assertFalse(cache.containsKey("a"));
        assertEquals(Optional.of("2"), cache.get("b"));
        assertEquals(1, cache.size());
    }

    @Test
    void testInvalidArgumentsThrow() {
        assertThrows(IllegalArgumentException.class, () -> new S3FifoCache<>(0));
        assertThrows(IllegalArgumentException.class, () -> new S3FifoCache<>(-5));
        assertThrows(IllegalArgumentException.class, () -> new S3FifoCache<>(10, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new S3FifoCache<>(10, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new S3FifoCache<>(10, Double.NaN));

        S3FifoCache<String, String> cache = new S3FifoCache<>(5);
        assertThrows(NullPointerException.class, () -> cache.put(null, "v"));
        assertThrows(NullPointerException.class, () -> cache.put("k", null));
        assertThrows(NullPointerException.class, () -> cache.get(null));
        assertThrows(NullPointerException.class, () -> cache.invalidate(null));
    }
}
