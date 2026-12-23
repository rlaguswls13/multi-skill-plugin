package com.msp.obs.cachestats;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CacheHitMissAnalyzerTest {

    @Test
    void computesHitMissRatiosAndEvictions() {
        CacheHitMissAnalyzer analyzer = new CacheHitMissAnalyzer();
        analyzer.recordHit("k1");
        analyzer.recordHit("k1");
        analyzer.recordHit("k2");
        analyzer.recordMiss("k3");
        analyzer.recordEviction();

        assertEquals(0.75, analyzer.hitRatio(), 1e-6);
        assertEquals(0.25, analyzer.missRatio(), 1e-6);
        assertEquals(1L, analyzer.evictionCount());
    }

    @Test
    void identifiesHotKeysAndSkewRatio() {
        CacheHitMissAnalyzer analyzer = new CacheHitMissAnalyzer();
        for (int i = 0; i < 8; i++) {
            analyzer.recordHit("hot");
        }
        analyzer.recordHit("cold1");
        analyzer.recordMiss("cold2");

        List<CacheHitMissAnalyzer.HotKey> top = analyzer.topHotKeys(1);
        assertEquals("hot", top.get(0).key());
        assertEquals(0.8, analyzer.hotKeySkewRatio(1), 1e-6);
    }

    @Test
    void handlesEmptyStateGracefully() {
        CacheHitMissAnalyzer analyzer = new CacheHitMissAnalyzer();
        assertEquals(0.0, analyzer.hitRatio(), 1e-6);
        assertEquals(0.0, analyzer.hotKeySkewRatio(3), 1e-6);
        assertTrue(analyzer.topHotKeys(5).isEmpty());
    }
}
