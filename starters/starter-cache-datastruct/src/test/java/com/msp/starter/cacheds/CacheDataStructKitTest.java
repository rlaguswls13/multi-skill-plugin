package com.msp.starter.cacheds;

import com.msp.cache.arc.ArcCache;
import com.msp.cache.clockpro.ClockProCache;
import com.msp.cache.lfu.LfuCache;
import com.msp.cache.s3fifo.S3FifoCache;
import com.msp.cache.twoqueue.TwoQueueCache;
import com.msp.cache.writebehind.WriteBehindCache;
import com.msp.cache.wtinylfu.WTinyLfuCache;
import com.msp.ds.fenwick.FenwickTree;
import com.msp.ds.rangeset.Range;
import com.msp.ds.rangeset.RangeSet;
import com.msp.ds.unionfind.DisjointSet;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CacheDataStructKitTest {

    @Test
    void testS3FifoCacheViaFacade() {
        S3FifoCache<String, String> cache = CacheDataStructKit.newS3FifoCache(10);
        cache.put("hot", "payload");
        cache.get("hot");
        cache.put("cold-1", "x"); // promotes hot -> main
        for (int i = 0; i < 30; i++) {
            cache.put("scan-" + i, "v" + i);
        }
        assertEquals(Optional.of("payload"), cache.get("hot"));
        assertTrue(cache.stats().evictions() >= 20);
    }

    @Test
    void testLfuCacheViaFacade() {
        LfuCache<String, Integer> cache = CacheDataStructKit.newLfuCache(2);
        cache.put("a", 100);
        cache.put("b", 200);
        cache.get("a");
        cache.put("c", 300); // evicts b (freq=1)

        assertTrue(cache.containsKey("a"));
        assertFalse(cache.containsKey("b"));
        assertTrue(cache.containsKey("c"));
        assertEquals(2L, cache.frequencyOf("a"));
    }

    @Test
    void testDisjointSetViaFacade() {
        DisjointSet<String> cluster = CacheDataStructKit.newDisjointSet(List.of("n1", "n2", "n3", "n4"));
        cluster.union("n1", "n2");
        cluster.union("n2", "n3");

        assertTrue(cluster.connected("n1", "n3"));
        assertFalse(cluster.connected("n1", "n4"));
        assertEquals(3, cluster.componentSize("n2"));
        assertEquals(2, cluster.componentCount());
    }

    @Test
    void testFenwickTreeViaFacade() {
        FenwickTree bit = CacheDataStructKit.fenwickTreeOf(4, 1, 3, 2, 5);
        assertEquals(15, bit.totalSum());
        assertEquals(6, bit.rangeSum(1, 3));
        assertEquals(2, bit.lowerBound(6)); // prefix sums: 4, 5, 8, 10, 15 -> idx 2

        bit.add(1, 4); // [4, 5, 3, 2, 5] -> prefix sums: 4, 9, 12, 14, 19
        assertEquals(1, bit.lowerBound(6));
    }

    @Test
    void testCoalescingRangeSetViaFacade() {
        RangeSet<Integer> windows = CacheDataStructKit.newIntegerRangeSet();
        windows.add(10, 20);
        windows.add(21, 30);
        assertEquals(List.of(CacheDataStructKit.closedRange(10, 30)), windows.asRanges());

        windows.remove(15, 25);
        assertEquals(List.of(Range.closed(10, 14), Range.closed(26, 30)), windows.asRanges());
        assertTrue(windows.encloses(10, 14));
        assertFalse(windows.contains(20));
    }

    @Test
    void testEndToEndStorageEngineSimulation() {
        // Combine all 5 skills:
        // 1. Track allocated disk page ranges with RangeSet
        RangeSet<Long> allocatedPages = CacheDataStructKit.newLongRangeSet();
        allocatedPages.add(0L, 99L);
        allocatedPages.add(100L, 199L);
        assertTrue(allocatedPages.encloses(0L, 199L));

        // 2. Track per-shard live record counts with FenwickTree and pick shard by weighted offset
        FenwickTree shardCounts = CacheDataStructKit.fenwickTreeOf(50, 30, 20, 100);
        int targetShard = shardCounts.lowerBound(85); // 50 + 30 + 20 = 100 >= 85 -> shard 2
        assertEquals(2, targetShard);

        // 3. Group replicas into fault domains with DisjointSet
        DisjointSet<String> domains = CacheDataStructKit.newDisjointSet(List.of("rack-a", "rack-b", "rack-c"));
        domains.union("rack-a", "rack-b");
        assertTrue(domains.connected("rack-a", "rack-b"));
        assertFalse(domains.connected("rack-a", "rack-c"));

        // 4. Cache hot blocks in S3-FIFO (scan resistant) and hot index metadata in O(1) LFU
        S3FifoCache<Long, String> blockCache = CacheDataStructKit.newS3FifoCache(20);
        LfuCache<String, Integer> indexMeta = CacheDataStructKit.newLfuCache(4);

        blockCache.put(42L, "page-42");
        indexMeta.put("shard-" + targetShard, 20);

        assertEquals(Optional.of("page-42"), blockCache.get(42L));
        assertEquals(Optional.of(20), indexMeta.get("shard-2"));
    }

    @Test
    void testWTinyLfuCacheViaFacade() {
        WTinyLfuCache<String, String> cache = CacheDataStructKit.newWTinyLfuCache(20, 0.10, 0.80);
        for (int i = 0; i < 8; i++) {
            cache.put("hot-" + i, "val-" + i);
            for (int r = 0; r < 5; r++) {
                cache.get("hot-" + i);
            }
        }
        for (int i = 0; i < 12; i++) {
            cache.put("warm-" + i, "w-" + i);
        }
        for (int i = 0; i < 100; i++) {
            cache.put("scan-" + i, "s-" + i);
        }
        assertTrue(cache.containsKey("hot-0"));
        assertTrue(cache.stats().rejections() >= 80);
    }

    @Test
    void testArcCacheViaFacade() {
        ArcCache<String, String> cache = CacheDataStructKit.newArcCache(4);
        cache.put("k1", "v1");
        cache.put("k2", "v2");
        cache.put("k3", "v3");
        cache.put("k4", "v4");
        cache.get("k3");
        cache.get("k4");
        cache.put("k5", "v5"); // evicts k1 -> B1
        cache.put("k1", "v1-again"); // B1 ghost hit -> adapts p upward

        assertTrue(cache.targetP() > 0);
        assertEquals(1L, cache.stats().b1Hits());
        assertEquals(Optional.of("v1-again"), cache.get("k1"));
    }

    @Test
    void testTwoQueueCacheViaFacade() {
        TwoQueueCache<String, String> cache = CacheDataStructKit.newTwoQueueCache(8);
        cache.put("hot", "payload");
        cache.get("hot"); // promotes to Am
        for (int i = 0; i < 50; i++) {
            cache.put("scan-" + i, "v-" + i);
        }
        assertEquals(Optional.of("payload"), cache.get("hot"));
        assertTrue(cache.stats().promotions() >= 1);
    }

    @Test
    void testClockProCacheViaFacade() {
        ClockProCache<String, String> cache = CacheDataStructKit.newClockProCache(4);
        cache.put("a", "1");
        cache.put("b", "2");
        cache.put("c", "3");
        cache.put("d", "4");
        cache.get("a");
        cache.get("b");
        cache.put("e", "5");

        assertTrue(cache.containsKey("a"));
        assertTrue(cache.containsKey("b"));
        assertTrue(cache.stats().secondChances() >= 2);
    }

    @Test
    void testWriteBehindCacheViaFacade() {
        Map<String, Integer> db = new HashMap<>();
        try (WriteBehindCache<String, Integer> cache = CacheDataStructKit.newWriteBehindCache(10, 0, db::putAll)) {
            cache.put("views", 1);
            cache.put("views", 2);
            cache.put("views", 3);
            assertEquals(1, cache.dirtyCount());
            assertEquals(2L, cache.stats().coalescedWrites());
        }
        assertEquals(3, db.get("views"));
    }

    @Test
    void testBatch2MultiTierCachePipelineViaFacade() {
        // Combine W-TinyLFU read-tier + Write-Behind coalescing write-tier + ARC adaptive tier
        Map<String, String> store = new HashMap<>();
        WTinyLfuCache<String, String> readTier = CacheDataStructKit.newWTinyLfuCache(16);
        ArcCache<String, String> adaptiveTier = CacheDataStructKit.newArcCache(8);

        try (WriteBehindCache<String, String> writeTier = CacheDataStructKit.newWriteBehindCache(8, 2, store::putAll)) {
            writeTier.put("user:1", "v1");
            writeTier.put("user:1", "v2"); // coalesced
            writeTier.put("user:2", "v1"); // triggers auto-flush (threshold=2)

            assertEquals("v2", store.get("user:1"));
            assertEquals("v1", store.get("user:2"));

            readTier.put("user:1", store.get("user:1"));
            adaptiveTier.put("user:2", store.get("user:2"));
            assertEquals(Optional.of("v2"), readTier.get("user:1"));
            assertEquals(Optional.of("v1"), adaptiveTier.get("user:2"));
        }
    }
}
