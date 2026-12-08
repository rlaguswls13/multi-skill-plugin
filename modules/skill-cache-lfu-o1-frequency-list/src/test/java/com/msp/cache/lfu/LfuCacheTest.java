package com.msp.cache.lfu;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class LfuCacheTest {

    @Test
    void testEvictsLeastFrequentlyUsedEntry() {
        LfuCache<String, Integer> cache = new LfuCache<>(2);
        cache.put("a", 1);
        cache.put("b", 2);

        // Access "a" twice so freq("a") = 3, freq("b") = 1
        assertEquals(Optional.of(1), cache.get("a"));
        assertEquals(Optional.of(1), cache.get("a"));
        assertEquals(3L, cache.frequencyOf("a"));
        assertEquals(1L, cache.frequencyOf("b"));

        // Inserting "c" must evict "b" (lowest frequency)
        cache.put("c", 3);
        assertFalse(cache.containsKey("b"));
        assertTrue(cache.containsKey("a"));
        assertTrue(cache.containsKey("c"));
        assertEquals(1L, cache.stats().evictions());
    }

    @Test
    void testLruTieBreakerWithinSameFrequencyBucket() {
        LfuCache<String, String> cache = new LfuCache<>(3);
        cache.put("k1", "v1"); // freq=1 (oldest)
        cache.put("k2", "v2"); // freq=1
        cache.put("k3", "v3"); // freq=1 (newest)

        // All have freq=1; inserting k4 must evict k1 (LRU in freq=1 bucket)
        cache.put("k4", "v4");
        assertFalse(cache.containsKey("k1"));
        assertTrue(cache.containsKey("k2"));
        assertTrue(cache.containsKey("k3"));
        assertTrue(cache.containsKey("k4"));

        // Promote k2 and k3 to freq=2 (k2 first, then k3, so k2 is LRU in freq=2)
        cache.get("k2");
        cache.get("k3");
        // Promote k4 to freq=3
        cache.get("k4");
        cache.get("k4");
        assertEquals(2L, cache.minFrequency());

        // Inserting k5 evicts k2 (LRU among minFreq=2)
        cache.put("k5", "v5");
        assertFalse(cache.containsKey("k2"));
        assertTrue(cache.containsKey("k3"));
        assertTrue(cache.containsKey("k4"));
        assertTrue(cache.containsKey("k5"));
    }

    @Test
    void testUpdateValueIncrementsFrequencyAndRefreshesRecency() {
        LfuCache<String, String> cache = new LfuCache<>(2);
        cache.put("a", "v1");
        cache.put("b", "v2");
        cache.put("a", "v1-updated"); // freq("a") becomes 2

        assertEquals(2L, cache.frequencyOf("a"));
        assertEquals(1L, cache.minFrequency());

        cache.put("c", "v3"); // evicts "b"
        assertEquals(Optional.of("v1-updated"), cache.get("a"));
        assertFalse(cache.containsKey("b"));
    }

    @Test
    void testInvalidateUpdatesMinFrequencyInO1() {
        LfuCache<String, Integer> cache = new LfuCache<>(3);
        cache.put("low", 1);
        cache.put("high", 2);
        cache.get("high");
        cache.get("high"); // freq=3

        assertEquals(1L, cache.minFrequency());
        assertEquals(Optional.of(1), cache.invalidate("low"));
        assertEquals(Optional.empty(), cache.invalidate("low"));
        assertEquals(3L, cache.minFrequency());
        assertEquals(1, cache.size());
    }

    @Test
    void testStatsAndClear() {
        LfuCache<Integer, String> cache = new LfuCache<>(2);
        cache.put(1, "one");
        cache.get(1);
        cache.get(99);

        LfuCacheStats stats = cache.stats();
        assertEquals(1, stats.hits());
        assertEquals(1, stats.misses());
        assertEquals(0.5, stats.hitRate(), 1e-9);

        cache.clear();
        assertEquals(0, cache.size());
        assertEquals(0L, cache.minFrequency());
    }

    @Test
    void testInvalidArgumentsThrow() {
        assertThrows(IllegalArgumentException.class, () -> new LfuCache<>(0));
        assertThrows(IllegalArgumentException.class, () -> new LfuCache<>(-1));
        LfuCache<String, String> cache = new LfuCache<>(2);
        assertThrows(NullPointerException.class, () -> cache.put(null, "v"));
        assertThrows(NullPointerException.class, () -> cache.put("k", null));
        assertThrows(NullPointerException.class, () -> cache.get(null));
        assertThrows(NullPointerException.class, () -> cache.invalidate(null));
    }
}
