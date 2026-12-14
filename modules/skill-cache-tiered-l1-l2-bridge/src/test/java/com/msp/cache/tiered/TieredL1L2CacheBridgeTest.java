package com.msp.cache.tiered;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TieredL1L2CacheBridgeTest {

    @Test
    void servesFromL1AndPromotesFromL2OnL1Eviction() {
        var l2 = TieredL1L2CacheBridge.<String, String>inMemoryStore();
        var bridge = new TieredL1L2CacheBridge<>(2, l2);
        bridge.put("k1", "v1");
        bridge.put("k2", "v2");
        bridge.put("k3", "v3"); // evicts k1 from L1, still in L2

        assertEquals(Optional.of("v3"), bridge.get("k3"));
        assertEquals(1L, bridge.stats().l1Hits());

        assertEquals(Optional.of("v1"), bridge.get("k1")); // promoted from L2
        assertEquals(1L, bridge.stats().l2Hits());
        assertEquals(1L, bridge.stats().promotions());
        assertEquals(Optional.of("v1"), bridge.get("k1")); // now L1 hit
        assertEquals(2L, bridge.stats().l1Hits());
    }

    @Test
    void invalidateRemovesFromBothTiers() {
        var bridge = new TieredL1L2CacheBridge<String, String>(4, TieredL1L2CacheBridge.inMemoryStore());
        bridge.put("a", "1");
        bridge.invalidate("a");
        assertTrue(bridge.get("a").isEmpty());
        assertEquals(1L, bridge.stats().misses());
    }

    @Test
    void invalidateL1OnlyPreservesL2ForRehydration() {
        var bridge = new TieredL1L2CacheBridge<String, String>(4, TieredL1L2CacheBridge.inMemoryStore());
        bridge.put("a", "1");
        bridge.invalidateL1Only("a");
        assertEquals(Optional.of("1"), bridge.get("a"));
        assertEquals(1L, bridge.stats().l2Hits());
    }
}
