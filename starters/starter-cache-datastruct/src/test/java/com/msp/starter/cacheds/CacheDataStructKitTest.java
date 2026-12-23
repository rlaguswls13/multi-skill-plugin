package com.msp.starter.cacheds;

import com.msp.cache.arc.ArcCache;
import com.msp.cache.clockpro.ClockProCache;
import com.msp.cache.lfu.LfuCache;
import com.msp.cache.negative.NegativeSentinelCache;
import com.msp.cache.refreshahead.RefreshAheadCache;
import com.msp.cache.s3fifo.S3FifoCache;
import com.msp.cache.swr.StaleWhileRevalidateCache;
import com.msp.cache.swr.SwrLookupResult;
import com.msp.cache.swr.SwrState;
import com.msp.cache.twoqueue.TwoQueueCache;
import com.msp.cache.writebehind.WriteBehindCache;
import com.msp.cache.writethrough.WriteThroughCache;
import com.msp.cache.writethrough.WriteThroughStore;
import com.msp.cache.wtinylfu.WTinyLfuCache;
import com.msp.cache.xfetch.XFetchCache;
import com.msp.ds.fenwick.FenwickTree;
import com.msp.ds.rangeset.Range;
import com.msp.ds.rangeset.RangeSet;
import com.msp.ds.unionfind.DisjointSet;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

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

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration delta) {
            this.current = this.current.plus(delta);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    @Test
    void testWriteThroughCacheViaFacade() {
        Map<String, String> db = new ConcurrentHashMap<>();
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        WriteThroughCache<String, String> cache = CacheDataStructKit.newWriteThroughCache(
                16, Duration.ofSeconds(30),
                WriteThroughStore.of(k -> Optional.ofNullable(db.get(k)), db::put, db::remove),
                clock);

        cache.put("order:1", "PAID");
        assertEquals("PAID", db.get("order:1"));
        assertEquals(Optional.of("PAID"), cache.get("order:1"));
        cache.invalidateLocal("order:1");
        assertEquals(Optional.of("PAID"), cache.get("order:1")); // read-through reload
        assertEquals(1L, cache.stats().loads());
    }

    @Test
    void testRefreshAheadCacheViaFacade() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger ver = new AtomicInteger();
        List<Runnable> tasks = new ArrayList<>();

        try (RefreshAheadCache<String, String> cache = CacheDataStructKit.newRefreshAheadCache(
                16, Duration.ofSeconds(10), Duration.ofSeconds(3),
                k -> "v" + ver.incrementAndGet(), tasks::add, clock)) {

            assertEquals(Optional.of("v1"), cache.get("token"));
            clock.advance(Duration.ofSeconds(8)); // inside refresh window
            assertEquals(Optional.of("v1"), cache.get("token")); // immediate serve
            assertEquals(1, tasks.size());
            tasks.removeFirst().run();
            assertEquals(Optional.of("v2"), cache.get("token"));
        }
    }

    @Test
    void testStaleWhileRevalidateCacheViaFacade() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicBoolean originDown = new AtomicBoolean(false);
        List<Runnable> tasks = new ArrayList<>();

        try (StaleWhileRevalidateCache<String, String> cache = CacheDataStructKit.newStaleWhileRevalidateCache(
                16, Duration.ofSeconds(10), Duration.ofSeconds(10), Duration.ofSeconds(60),
                k -> {
                    if (originDown.get()) {
                        throw new IllegalStateException("origin down");
                    }
                    return "catalog-v1";
                }, tasks::add, clock)) {

            assertEquals("catalog-v1", cache.get("items"));
            clock.advance(Duration.ofSeconds(15)); // SWR window
            SwrLookupResult<String> swr = cache.getWithState("items");
            assertEquals(SwrState.STALE_REVALIDATING, swr.state());
            assertEquals(1, tasks.size());

            originDown.set(true);
            clock.advance(Duration.ofSeconds(20)); // past SWR, inside SIE
            SwrLookupResult<String> sie = cache.getWithState("items");
            assertEquals(SwrState.STALE_ON_ERROR, sie.state());
            assertEquals("catalog-v1", sie.value());
        }
    }

    @Test
    void testXFetchCacheViaFacade() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger loads = new AtomicInteger();
        XFetchCache<String, String> cache = CacheDataStructKit.newXFetchCache(
                16, Duration.ofSeconds(10), 1.0, clock, () -> Math.exp(-1.0));

        String v1 = cache.get("agg", k -> {
            clock.advance(Duration.ofSeconds(2));
            return "agg-" + loads.incrementAndGet();
        });
        assertEquals("agg-1", v1);

        clock.advance(Duration.ofSeconds(8)); // remaining 2s == -delta*beta*ln(e^-1)
        String v2 = cache.get("agg", k -> {
            clock.advance(Duration.ofSeconds(2));
            return "agg-" + loads.incrementAndGet();
        });
        assertEquals("agg-2", v2);
        assertEquals(1L, cache.stats().earlyRecomputations());
    }

    @Test
    void testNegativeSentinelCacheViaFacade() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger originCalls = new AtomicInteger();
        NegativeSentinelCache<String, String> cache = CacheDataStructKit.newNegativeSentinelCache(
                16, Duration.ofMinutes(5), Duration.ofSeconds(10), clock);

        assertEquals(Optional.empty(), cache.get("missing-user", k -> {
            originCalls.incrementAndGet();
            return Optional.empty();
        }));
        assertEquals(Optional.empty(), cache.get("missing-user", k -> {
            originCalls.incrementAndGet();
            return Optional.empty();
        }));
        assertEquals(1, originCalls.get());
        assertTrue(cache.isNegativelyCached("missing-user"));
        assertEquals(1L, cache.stats().negativeHits());
    }

    @Test
    void testBatch4CacheSkillsViaFacade() {
        var tiered = CacheDataStructKit.<String, String>newTieredL1L2Cache(2,
                com.msp.cache.tiered.TieredL1L2CacheBridge.inMemoryStore());
        tiered.put("a", "1");
        assertEquals(Optional.of("1"), tiered.get("a"));

        var tagged = CacheDataStructKit.<String, String>newTagInvalidationCache();
        tagged.put("p1", "item", "electronics");
        assertEquals(1, tagged.invalidateTag("electronics"));

        var trie = CacheDataStructKit.<String>newPrefixTrieCache();
        trie.put("ns:a:1", "v1");
        assertEquals(1, trie.invalidatePrefix("ns:a:"));

        var weighted = CacheDataStructKit.<String, String>newWeightBoundedCache(5, String::length);
        assertTrue(weighted.put("k", "1234"));
        assertFalse(weighted.put("big", "123456"));

        var jitter = CacheDataStructKit.<String, String>newTtlJitterCache(Duration.ofSeconds(30), 0.1);
        jitter.put("j1", "val");
        assertEquals(Optional.of("val"), jitter.get("j1"));
    }

    @Test
    void testBatch5CacheAndDsSkillsViaFacade() {
        var tw = CacheDataStructKit.<String, String>newTimingWheelMap(4);
        tw.put("a", "1", 2);
        assertEquals(List.of("a"), tw.advanceTicks(2));

        var soft = CacheDataStructKit.<String, String>newSoftReferenceCache();
        String s = "payload";
        soft.put("k", s);
        assertEquals(Optional.of("payload"), soft.get("k"));

        var bpt = CacheDataStructKit.<Integer, String>newBPlusTree(4);
        bpt.put(1, "one");
        bpt.put(2, "two");
        assertEquals(2, bpt.rangeQuery(1, 2).size());

        var sl = CacheDataStructKit.<Integer, String>newOrderedSkipList(new java.util.Random(1L));
        sl.put(10, "ten");
        assertEquals(Optional.of("ten"), sl.get(10));

        var treap = CacheDataStructKit.<Integer>newRandomizedTreap(new java.util.Random(1L));
        treap.insert(30);
        treap.insert(10);
        assertEquals(10, treap.kthSmallest(0));
    }

    @Test
    void testBatch6DataStructSkillsViaFacade() {
        var avl = CacheDataStructKit.<Integer>newAvlRankedTree();
        avl.insert(20); avl.insert(10); avl.insert(30);
        assertEquals(20, avl.select(1));

        var seg = CacheDataStructKit.newLazySegmentTree(new long[]{1, 2, 3});
        seg.rangeAdd(0, 2, 10);
        assertEquals(36L, seg.rangeSum(0, 2));

        var ph = CacheDataStructKit.<Integer>newPairingHeap();
        ph.insert(5); ph.insert(2);
        assertEquals(Optional.of(2), ph.extractMin());

        var mm = CacheDataStructKit.<Integer>newMinMaxHeap();
        mm.offer(10); mm.offer(1); mm.offer(50);
        assertEquals(Optional.of(1), mm.pollMin());
        assertEquals(Optional.of(50), mm.pollMax());

        var ipq = CacheDataStructKit.<String, Integer>newIndexedPriorityQueue();
        ipq.put("a", 10); ipq.put("b", 5); ipq.put("a", 1);
        assertEquals("a", ipq.pollMin().orElseThrow().key());
    }

    @Test
    void testBatch7DataStructSkillsViaFacade() {
        var lru = CacheDataStructKit.<String>newLruIndexedSet(2);
        lru.add("a"); lru.add("b");
        assertEquals(Optional.of("a"), lru.add("c"));

        var bm = CacheDataStructKit.<String, Integer>newBiMap();
        bm.put("k", 1);
        assertEquals("k", bm.getKey(1));

        var mm = CacheDataStructKit.<String, String>newSetMultiMap();
        mm.put("g", "a"); mm.put("g", "b");
        assertEquals(2, mm.totalValueCount());

        var tbl = CacheDataStructKit.<String, String, Integer>newSparseTable2D();
        tbl.put("r1", "c1", 99);
        assertEquals(99, tbl.get("r1", "c1"));

        var rm = CacheDataStructKit.<String>newRangeMap();
        rm.put(0, 10, "A");
        assertEquals(Optional.of("A"), rm.get(5));
    }

    @Test
    void testBatch8DataStructSkillsViaFacade() {
        assertEquals("Hello Java", CacheDataStructKit.newRope("Hello").insert(5, " Java").toString());

        var gb = CacheDataStructKit.newGapBuffer("abc");
        gb.moveCursor(1);
        gb.insert("X");
        assertEquals("aXbc", gb.toString());

        var pt = CacheDataStructKit.newPieceTable("hi");
        pt.insert(2, "!");
        assertTrue(pt.undo());
        assertEquals("hi", pt.text());

        var hamt = CacheDataStructKit.<String, Integer>emptyPersistentMap().put("k", 7);
        assertEquals(Optional.of(7), hamt.get("k"));

        var dq = CacheDataStructKit.<Integer>newCircularEvictingDeque(2);
        dq.offerLast(1); dq.offerLast(2);
        assertEquals(Optional.of(1), dq.offerLast(3));
    }

    @Test
    void testBatch9DataStructSkillsViaFacade() {
        int[] a = {3, -1, 2};
        CacheDataStructKit.radixSortInts(a);
        assertArrayEquals(new int[]{-1, 2, 3}, a);

        assertEquals(List.of("a", "b"), CacheDataStructKit.timSortCopy(List.of("b", "a"), java.util.Comparator.naturalOrder()));

        var imap = CacheDataStructKit.newPrimitiveIntHashMap();
        imap.put(7, 70);
        assertEquals(70, imap.getOrDefault(7, -1));

        var bs = CacheDataStructKit.newRankSelectBitSet(128, 2, 65);
        assertEquals(65, bs.select1(2));

        var art = CacheDataStructKit.<Integer>newAdaptiveRadixTree();
        art.put("alpha", 1);
        assertEquals(1, art.get("alpha"));
    }

    @Test
    void testBatch10DataStructSkillsViaFacade() {
        var bf = CacheDataStructKit.newBloomBlockSkipIndex(256, 3).indexBlock("b1", List.of("k1"));
        assertTrue(bf.candidateBlocks("k1").contains("b1"));
        int[] docs = {2, 10, 50};
        assertArrayEquals(docs, CacheDataStructKit.decodeDeltaVarintPostings(CacheDataStructKit.encodeDeltaVarintPostings(docs)));
        assertEquals(4, CacheDataStructKit.newByteSlabArena(16).allocate(4).length());
        var interner = CacheDataStructKit.newBoundedStringInterner(4);
        String s = new String("abc");
        assertSame(interner.intern(s), interner.intern(new String("abc")));
        assertEquals("ok", CacheDataStructKit.<String>newWildcardPathTrie().register("/a/*", "ok").match("/a/b").orElseThrow());
    }
}
