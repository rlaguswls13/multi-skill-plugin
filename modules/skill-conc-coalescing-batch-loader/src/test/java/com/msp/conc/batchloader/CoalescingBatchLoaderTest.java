package com.msp.conc.batchloader;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CoalescingBatchLoaderTest {

    @Test
    void deduplicatesAndCoalescesKeysIntoSingleBatchCall() {
        AtomicInteger calls = new AtomicInteger();
        var loader = new CoalescingBatchLoader<String, String>(10, keys -> {
            calls.incrementAndGet();
            Map<String, String> out = new LinkedHashMap<>();
            for (String k : keys) out.put(k, "val:" + k);
            return out;
        });

        var f1 = loader.load("u1");
        var f2 = loader.load("u1");
        var f3 = loader.load("u2");
        assertSame(f1, f2);

        assertEquals(2, loader.dispatch());
        assertEquals(1, calls.get());
        assertEquals("val:u1", f1.join());
        assertEquals("val:u2", f3.join());
    }

    @Test
    void autoDispatchesWhenMaxBatchSizeReached() {
        AtomicInteger calls = new AtomicInteger();
        var loader = new CoalescingBatchLoader<Integer, Integer>(2, keys -> {
            calls.incrementAndGet();
            Map<Integer, Integer> out = new LinkedHashMap<>();
            for (Integer k : keys) out.put(k, k * 10);
            return out;
        });

        var f1 = loader.load(1);
        var f2 = loader.load(2);
        assertEquals(1, calls.get());
        assertEquals(10, f1.join());
        assertEquals(20, f2.join());
    }

    @Test
    void propagatesBatchFailureToAllPendingFutures() {
        var loader = new CoalescingBatchLoader<String, String>(5, keys -> {
            throw new IllegalStateException("db down");
        });
        var f1 = loader.load("k1");
        loader.dispatch();
        assertThrows(CompletionException.class, f1::join);
    }
}
