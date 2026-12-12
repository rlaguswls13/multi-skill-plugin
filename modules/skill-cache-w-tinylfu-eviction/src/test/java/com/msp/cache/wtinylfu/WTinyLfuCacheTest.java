package com.msp.cache.wtinylfu;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class WTinyLfuCacheTest {

    @Test
    void testBasicPutGetUpdateAndInvalidate() {
        WTinyLfuCache<String, Integer> cache = new WTinyLfuCache<>(10);
        assertEquals(Optional.empty(), cache.put("a", 1));
        assertEquals(Optional.of(1), cache.get("a"));
        assertEquals(Optional.of(1), cache.put("a", 2));
        assertEquals(Optional.of(2), cache.get("a"));

        assertEquals(Optional.of(2), cache.invalidate("a"));
        assertFalse(cache.containsKey("a"));
        assertEquals(Optional.empty(), cache.get("a"));
        assertEquals(0, cache.size());
    }

    @Test
    void testTinyLfuAdmissionFilterRejectsOneHitWonders() {
        WTinyLfuCache<String, String> cache = new WTinyLfuCache<>(20, 0.10, 0.80);
        // Populate 10 hot keys and build high frequency
        for (int i = 0; i < 10; i++) {
            String key = "hot-" + i;
            cache.put(key, "val-" + i);
            for (int r = 0; r < 6; r++) {
                cache.get(key);
            }
        }
        // Fill remaining main slots
        for (int i = 0; i < 10; i++) {
            cache.put("warm-" + i, "w-" + i);
        }

        // Flood with 120 one-hit-wonder scan keys within aging window
        for (int i = 0; i < 120; i++) {
            cache.put("scan-" + i, "s-" + i);
        }

        int hotSurvived = 0;
        for (int i = 0; i < 10; i++) {
            if (cache.containsKey("hot-" + i)) {
                hotSurvived++;
            }
        }
        assertTrue(hotSurvived >= 9, "Expected almost all hot keys to survive scan, survived=" + hotSurvived);
        assertTrue(cache.stats().rejections() >= 100);
        assertTrue(cache.size() <= 20);
    }

    @Test
    void testProbationToProtectedPromotionAndDemotion() {
        WTinyLfuCache<String, String> cache = new WTinyLfuCache<>(10, 0.20, 0.50);
        // Fill window (2) and push into probation
        cache.put("k1", "v1");
        cache.put("k2", "v2");
        cache.put("k3", "v3"); // evicts k1 from window -> probation
        assertEquals(1, cache.stats().probationSize());

        // Access k1 in probation -> promotes to protected
        assertEquals(Optional.of("v1"), cache.get("k1"));
        assertEquals(1, cache.stats().protectedSize());
        assertEquals(0, cache.stats().probationSize());
    }

    @Test
    void testFrequencySketchPeriodicHalvingReset() {
        WTinyLfuCache<String, Integer> cache = new WTinyLfuCache<>(5);
        cache.put("hot", 1);
        for (int i = 0; i < 14; i++) {
            cache.get("hot");
        }
        int freqBeforeReset = cache.frequencyEstimate("hot");
        assertTrue(freqBeforeReset >= 10);

        // Trigger enough increments to exceed sampleSize (5 * 10 = 50)
        for (int i = 0; i < 60; i++) {
            cache.get("probe-" + i);
        }
        assertTrue(cache.stats().sketchResets() >= 1);
        assertTrue(cache.frequencyEstimate("hot") < freqBeforeReset);
    }

    @Test
    void testCapacityOneEdgeCase() {
        WTinyLfuCache<String, String> cache = new WTinyLfuCache<>(1);
        cache.put("a", "1");
        assertEquals(Optional.of("1"), cache.get("a"));
        cache.put("b", "2");
        assertFalse(cache.containsKey("a"));
        assertEquals(Optional.of("2"), cache.get("b"));
        assertEquals(1, cache.size());
        assertEquals(1L, cache.stats().evictions());
    }

    @Test
    void testValidationAndClear() {
        assertThrows(IllegalArgumentException.class, () -> new WTinyLfuCache<>(0));
        assertThrows(IllegalArgumentException.class, () -> new WTinyLfuCache<>(10, 0.0, 0.8));
        assertThrows(IllegalArgumentException.class, () -> new WTinyLfuCache<>(10, 0.1, 1.0));

        WTinyLfuCache<String, String> cache = new WTinyLfuCache<>(5);
        assertThrows(NullPointerException.class, () -> cache.put(null, "v"));
        assertThrows(NullPointerException.class, () -> cache.put("k", null));
        assertThrows(NullPointerException.class, () -> cache.get(null));

        cache.put("x", "y");
        cache.get("x");
        cache.get("missing");
        assertEquals(0.5, cache.stats().hitRate(), 1e-9);
        assertEquals(0.5, cache.stats().missRate(), 1e-9);

        cache.clear();
        assertEquals(0, cache.size());
        assertEquals(0L, cache.stats().hits());
        assertEquals(0L, cache.stats().misses());
    }
}
