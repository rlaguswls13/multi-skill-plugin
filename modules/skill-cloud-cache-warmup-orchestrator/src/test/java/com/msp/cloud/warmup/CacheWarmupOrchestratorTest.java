package com.msp.cloud.warmup;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

class CacheWarmupOrchestratorTest {

    @Test
    void warmsUpHotKeysInParallelAndOpensReadinessGate() {
        var orch = new CacheWarmupOrchestrator<String, String>(0.8);
        Map<String, String> cache = new ConcurrentHashMap<>();
        var report = orch.warmUp(List.of("k1", "k2", "k3"), k -> "val-" + k, cache::put);
        assertTrue(report.ready());
        assertTrue(orch.isReady());
        assertEquals(3, cache.size());
    }

    @Test
    void blocksReadinessWhenFailureRateExceedsThreshold() {
        var orch = new CacheWarmupOrchestrator<String, String>(0.9);
        Map<String, String> cache = new ConcurrentHashMap<>();
        var report = orch.warmUp(List.of("ok", "boom"), k -> {
            if ("boom".equals(k)) throw new RuntimeException("db error");
            return "v";
        }, cache::put);
        assertFalse(report.ready());
        assertEquals(1, report.succeeded());
        assertEquals(1, report.failed());
    }

    @Test
    void marksReadyImmediatelyForEmptyKeyList() {
        var orch = new CacheWarmupOrchestrator<String, String>(1.0);
        assertTrue(orch.warmUp(List.of(), k -> k, (k, v) -> {}).ready());
    }
}
