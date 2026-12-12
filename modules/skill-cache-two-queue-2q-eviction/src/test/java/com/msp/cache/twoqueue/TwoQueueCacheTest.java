package com.msp.cache.twoqueue;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TwoQueueCacheTest {

    @Test
    void testFirstAccessStaysInA1InAndSecondAccessPromotesToAm() {
        TwoQueueCache<String, Integer> cache = new TwoQueueCache<>(8); // A1in=2, Am=6
        cache.put("a", 1);
        assertEquals(1, cache.stats().a1InSize());
        assertEquals(0, cache.stats().amSize());

        // Second access promotes "a" from A1in -> Am
        assertEquals(Optional.of(1), cache.get("a"));
        assertEquals(0, cache.stats().a1InSize());
        assertEquals(1, cache.stats().amSize());
        assertEquals(1L, cache.stats().promotions());
    }

    @Test
    void testGhostHitInA1OutPromotesDirectlyToAm() {
        TwoQueueCache<String, String> cache = new TwoQueueCache<>(8, 0.25, 0.50); // A1in=2, Am=6, A1out=4
        cache.put("k1", "v1");
        cache.put("k2", "v2");
        cache.put("k3", "v3"); // evicts k1 from A1in -> A1out
        assertFalse(cache.containsKey("k1"));
        assertEquals(1, cache.stats().a1OutSize());

        // Re-inserting k1 hits A1out ghost -> promotes straight to Am
        cache.put("k1", "v1-reloaded");
        assertEquals(1L, cache.stats().ghostHits());
        assertEquals(1L, cache.stats().promotions());
        assertEquals(1, cache.stats().amSize());
        assertEquals(Optional.of("v1-reloaded"), cache.get("k1"));
    }

    @Test
    void testScanResistanceProtectsAmWorkingSet() {
        TwoQueueCache<String, String> cache = new TwoQueueCache<>(12); // A1in=3, Am=9
        for (int i = 0; i < 6; i++) {
            cache.put("hot-" + i, "val-" + i);
            cache.get("hot-" + i); // promote to Am
        }
        assertEquals(6, cache.stats().amSize());

        // Flood with 200 sequential one-hit keys
        for (int i = 0; i < 200; i++) {
            cache.put("scan-" + i, "s-" + i);
        }

        for (int i = 0; i < 6; i++) {
            assertTrue(cache.containsKey("hot-" + i), "Hot key should survive scan: hot-" + i);
        }
        assertTrue(cache.size() <= 12);
        assertTrue(cache.stats().evictions() >= 190);
    }

    @Test
    void testAmLruEvictionOrder() {
        TwoQueueCache<String, Integer> cache = new TwoQueueCache<>(4, 0.25, 0.50); // A1in=1, Am=3
        cache.put("a", 1);
        cache.get("a"); // Am=[a]
        cache.put("b", 2);
        cache.get("b"); // Am=[a, b]
        cache.put("c", 3);
        cache.get("c"); // Am=[a, b, c]

        // Refresh "a" so "b" becomes LRU of Am
        assertEquals(Optional.of(1), cache.get("a"));
        cache.put("d", 4);
        cache.get("d"); // promotes d into Am -> evicts LRU ("b")

        assertTrue(cache.containsKey("a"));
        assertFalse(cache.containsKey("b"));
        assertTrue(cache.containsKey("c"));
        assertTrue(cache.containsKey("d"));
    }

    @Test
    void testCapacityOneAndInvalidate() {
        TwoQueueCache<String, String> cache = new TwoQueueCache<>(1);
        cache.put("x", "1");
        assertEquals(Optional.of("1"), cache.get("x"));
        cache.put("y", "2");
        assertFalse(cache.containsKey("x"));
        assertEquals(Optional.of("2"), cache.invalidate("y"));
        assertEquals(0, cache.size());
    }

    @Test
    void testValidationAndClear() {
        assertThrows(IllegalArgumentException.class, () -> new TwoQueueCache<>(0));
        assertThrows(IllegalArgumentException.class, () -> new TwoQueueCache<>(10, 0.0, 0.5));
        assertThrows(IllegalArgumentException.class, () -> new TwoQueueCache<>(10, 0.25, 0.0));

        TwoQueueCache<String, String> cache = new TwoQueueCache<>(6);
        assertThrows(NullPointerException.class, () -> cache.put(null, "v"));
        assertThrows(NullPointerException.class, () -> cache.put("k", null));
        assertThrows(NullPointerException.class, () -> cache.get(null));

        cache.put("a", "1");
        cache.get("a");
        cache.get("missing");
        assertEquals(0.5, cache.stats().hitRate(), 1e-9);
        assertEquals(0.5, cache.stats().missRate(), 1e-9);

        cache.clear();
        assertEquals(0, cache.size());
        assertEquals(0L, cache.stats().hits());
    }
}
