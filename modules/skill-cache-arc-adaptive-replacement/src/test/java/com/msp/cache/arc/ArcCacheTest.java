package com.msp.cache.arc;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ArcCacheTest {

    @Test
    void testBasicPutGetPromotionToT2AndInvalidate() {
        ArcCache<String, Integer> cache = new ArcCache<>(4);
        assertEquals(Optional.empty(), cache.put("a", 1));
        assertEquals(1, cache.stats().t1Size());
        assertEquals(0, cache.stats().t2Size());

        // Second access moves "a" from T1 -> T2
        assertEquals(Optional.of(1), cache.get("a"));
        assertEquals(0, cache.stats().t1Size());
        assertEquals(1, cache.stats().t2Size());

        // Update existing key
        assertEquals(Optional.of(1), cache.put("a", 10));
        assertEquals(Optional.of(10), cache.get("a"));

        assertEquals(Optional.of(10), cache.invalidate("a"));
        assertFalse(cache.containsKey("a"));
        assertEquals(0, cache.size());
    }

    @Test
    void testB1GhostHitIncreasesTargetP() {
        ArcCache<String, String> cache = new ArcCache<>(4);
        // Fill T1 with 4 keys, promote 2 to T2 so replacement pushes T1 entries to B1
        cache.put("k1", "v1");
        cache.put("k2", "v2");
        cache.put("k3", "v3");
        cache.put("k4", "v4");
        cache.get("k3");
        cache.get("k4");
        // Now T1=[k1, k2], T2=[k3, k4], p=0
        cache.put("k5", "v5"); // evicts k1 from T1 -> B1
        assertFalse(cache.containsKey("k1"));
        assertEquals(1, cache.stats().b1Size());
        assertEquals(0, cache.targetP());

        // Re-insert k1 (ghost hit in B1) -> p increases, k1 enters T2
        cache.put("k1", "v1-reloaded");
        assertTrue(cache.targetP() > 0);
        assertEquals(1L, cache.stats().b1Hits());
        assertTrue(cache.containsKey("k1"));
        assertEquals(4, cache.size());
    }

    @Test
    void testB2GhostHitDecreasesTargetP() {
        ArcCache<String, String> cache = new ArcCache<>(4);
        // Create entries in T2 and increase p via B1 hit first
        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");
        cache.put("d", "4");
        cache.get("c");
        cache.get("d");
        cache.put("e", "5"); // a -> B1
        cache.put("a", "1"); // B1 hit -> p rises to 1, a -> T2
        int pAfterB1 = cache.targetP();
        assertTrue(pAfterB1 >= 1);

        // Push another entry into B1 and hit it to raise p further
        cache.put("f", "6"); // b -> B1
        cache.put("b", "2"); // B1 hit -> p rises to 2, T2=[c, d, a, b] (or one evicted to B2)
        // Force a T2 eviction into B2
        cache.put("g", "7");
        cache.put("h", "8");
        assertTrue(cache.stats().b2Size() > 0);

        // Re-insert a key evicted from T2 (c was LRU of T2)
        int pBeforeB2 = cache.targetP();
        cache.put("c", "3-reloaded");
        assertTrue(cache.stats().b2Hits() >= 1);
        assertTrue(cache.targetP() < pBeforeB2);
    }

    @Test
    void testScanResistancePreservesFrequentT2WorkingSet() {
        ArcCache<String, String> cache = new ArcCache<>(10);
        // Build 6 hot entries in T2
        for (int i = 0; i < 6; i++) {
            cache.put("hot-" + i, "val-" + i);
            cache.get("hot-" + i);
        }
        // Sequential scan of 100 one-hit keys
        for (int i = 0; i < 100; i++) {
            cache.put("scan-" + i, "s-" + i);
        }
        int survived = 0;
        for (int i = 0; i < 6; i++) {
            if (cache.containsKey("hot-" + i)) {
                survived++;
            }
        }
        assertEquals(6, survived, "All 6 T2 hot keys should survive sequential scan when p=0");
        assertEquals(10, cache.size());
    }

    @Test
    void testCapacityOneAndStatsInvariant() {
        ArcCache<String, Integer> cache = new ArcCache<>(1);
        cache.put("x", 1);
        assertEquals(Optional.of(1), cache.get("x"));
        cache.put("y", 2);
        assertEquals(1, cache.size());
        assertTrue(cache.containsKey("y"));
        assertFalse(cache.containsKey("x"));
        assertTrue(cache.stats().evictions() >= 1);
    }

    @Test
    void testValidationAndClear() {
        assertThrows(IllegalArgumentException.class, () -> new ArcCache<>(0));
        ArcCache<String, String> cache = new ArcCache<>(3);
        assertThrows(NullPointerException.class, () -> cache.put(null, "v"));
        assertThrows(NullPointerException.class, () -> cache.put("k", null));
        assertThrows(NullPointerException.class, () -> cache.get(null));

        cache.put("k1", "v1");
        cache.get("k1");
        cache.get("missing");
        assertEquals(0.5, cache.stats().hitRate(), 1e-9);
        assertEquals(0.5, cache.stats().missRate(), 1e-9);

        cache.clear();
        assertEquals(0, cache.size());
        assertEquals(0, cache.targetP());
        assertEquals(0L, cache.stats().hits());
    }
}
