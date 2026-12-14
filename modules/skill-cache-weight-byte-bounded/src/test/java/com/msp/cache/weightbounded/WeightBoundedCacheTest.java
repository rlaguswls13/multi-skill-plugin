package com.msp.cache.weightbounded;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class WeightBoundedCacheTest {

    @Test
    void evictsLruEntriesToStayWithinByteBudget() {
        var cache = new WeightBoundedCache<String, byte[]>(10, arr -> arr.length);
        assertTrue(cache.put("a", new byte[4]));
        assertTrue(cache.put("b", new byte[4]));
        assertTrue(cache.get("a").isPresent()); // 'a' becomes MRU, 'b' is LRU
        assertTrue(cache.put("c", new byte[5])); // evicts 'b' (weight 4+5=9 <= 10)

        assertTrue(cache.get("a").isPresent());
        assertTrue(cache.get("b").isEmpty());
        assertTrue(cache.get("c").isPresent());
        assertEquals(9L, cache.currentWeight());
        assertEquals(1L, cache.evictions());
    }

    @Test
    void rejectsOversizedEntryWithoutEvictingExistingItems() {
        var cache = new WeightBoundedCache<String, String>(5, String::length);
        assertTrue(cache.put("ok", "1234"));
        assertFalse(cache.put("huge", "123456"));
        assertEquals(Optional.of("1234"), cache.get("ok"));
        assertEquals(4L, cache.currentWeight());
    }

    @Test
    void updatesWeightAccuratelyOnOverwriteAndRemove() {
        var cache = new WeightBoundedCache<String, String>(10, String::length);
        cache.put("k", "1234");
        cache.put("k", "123456");
        assertEquals(6L, cache.currentWeight());
        assertTrue(cache.remove("k"));
        assertEquals(0L, cache.currentWeight());
    }
}
