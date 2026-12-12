package com.msp.cache.clockpro;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ClockProCacheTest {

    @Test
    void testBasicPutGetUpdateAndInvalidate() {
        ClockProCache<String, Integer> cache = new ClockProCache<>(4);
        assertEquals(Optional.empty(), cache.put("a", 1));
        assertEquals(Optional.of(1), cache.get("a"));
        assertEquals(Optional.of(1), cache.put("a", 2));
        assertEquals(Optional.of(2), cache.get("a"));

        assertEquals(Optional.of(2), cache.invalidate("a"));
        assertFalse(cache.containsKey("a"));
        assertEquals(0, cache.size());
    }

    @Test
    void testSecondChancePromotesReferencedColdEntriesToHot() {
        ClockProCache<String, String> cache = new ClockProCache<>(4);
        cache.put("hot1", "v1");
        cache.put("hot2", "v2");
        cache.put("cold1", "v3");
        cache.put("cold2", "v4");

        // Reference hot1 and hot2 before eviction sweep
        assertEquals(Optional.of("v1"), cache.get("hot1"));
        assertEquals(Optional.of("v2"), cache.get("hot2"));

        // Insert new entry -> handCold grants second chance to hot1/hot2 and evicts unreferenced cold1
        cache.put("new1", "v5");
        assertTrue(cache.containsKey("hot1"));
        assertTrue(cache.containsKey("hot2"));
        assertTrue(cache.stats().secondChances() >= 2);
        assertTrue(cache.stats().promotions() >= 1);
        assertEquals(4, cache.size());
    }

    @Test
    void testGhostTestHitPromotesAndAdaptsColdTarget() {
        ClockProCache<String, String> cache = new ClockProCache<>(4);
        cache.put("k1", "v1");
        cache.put("k2", "v2");
        cache.put("k3", "v3");
        cache.put("k4", "v4");
        cache.put("k5", "v5"); // evicts k1 -> TEST ghost

        assertFalse(cache.containsKey("k1"));
        assertEquals(1, cache.stats().testSize());
        int targetBefore = cache.coldTarget();

        // Re-insert k1 (TEST ghost hit) -> coldTarget increases and k1 promotes to HOT
        cache.put("k1", "v1-again");
        assertTrue(cache.containsKey("k1"));
        assertTrue(cache.coldTarget() >= targetBefore);
        assertTrue(cache.stats().promotions() >= 1);
        assertEquals(4, cache.size());
    }

    @Test
    void testScanResistanceProtectsReferencedWorkingSet() {
        ClockProCache<String, String> cache = new ClockProCache<>(10);
        for (int i = 0; i < 4; i++) {
            cache.put("hot-" + i, "val-" + i);
            cache.get("hot-" + i);
        }
        // Trigger sweep so hot entries become HOT, then flood with one-hit keys
        for (int i = 0; i < 6; i++) {
            cache.put("warm-" + i, "w-" + i);
        }
        for (int i = 0; i < 4; i++) {
            cache.get("hot-" + i);
        }
        for (int i = 0; i < 100; i++) {
            cache.put("scan-" + i, "s-" + i);
            // Periodic touch of hot set
            if (i % 10 == 0) {
                for (int h = 0; h < 4; h++) {
                    cache.get("hot-" + h);
                }
            }
        }

        int survived = 0;
        for (int i = 0; i < 4; i++) {
            if (cache.containsKey("hot-" + i)) {
                survived++;
            }
        }
        assertEquals(4, survived);
        assertEquals(10, cache.size());
        assertTrue(cache.stats().evictions() >= 90);
    }

    @Test
    void testCapacityOneEdgeCase() {
        ClockProCache<String, Integer> cache = new ClockProCache<>(1);
        cache.put("a", 1);
        assertEquals(Optional.of(1), cache.get("a"));
        cache.put("b", 2);
        assertFalse(cache.containsKey("a"));
        assertEquals(Optional.of(2), cache.get("b"));
        assertEquals(1, cache.size());
        assertTrue(cache.stats().secondChances() >= 1);
        assertTrue(cache.stats().evictions() >= 1);
    }

    @Test
    void testValidationAndClear() {
        assertThrows(IllegalArgumentException.class, () -> new ClockProCache<>(0));
        ClockProCache<String, String> cache = new ClockProCache<>(4);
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
        assertEquals(0, cache.stats().testSize());
        assertEquals(0L, cache.stats().hits());
    }
}
