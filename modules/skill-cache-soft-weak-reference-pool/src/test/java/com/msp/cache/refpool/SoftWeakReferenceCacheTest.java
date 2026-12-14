package com.msp.cache.refpool;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SoftWeakReferenceCacheTest {

    @Test
    void storesAndRetrievesSoftReferencedEntries() {
        var cache = new SoftWeakReferenceCache<String, String>(SoftWeakReferenceCache.Strength.SOFT);
        String strong = "retained-payload";
        cache.put("k1", strong);
        assertEquals(Optional.of("retained-payload"), cache.get("k1"));
        assertEquals(1, cache.approximateSize());
    }

    @Test
    void supportsWeakReferenceModeAndExplicitRemoval() {
        var cache = new SoftWeakReferenceCache<String, Object>(SoftWeakReferenceCache.Strength.WEAK);
        Object strong = new Object();
        cache.put("k1", strong);
        assertTrue(cache.get("k1").isPresent());
        assertTrue(cache.remove("k1"));
        assertTrue(cache.get("k1").isEmpty());
    }

    @Test
    void expungeRunsSafelyOnEmptyQueue() {
        var cache = new SoftWeakReferenceCache<String, String>(SoftWeakReferenceCache.Strength.SOFT);
        assertEquals(0, cache.expungeStaleEntries());
    }
}
