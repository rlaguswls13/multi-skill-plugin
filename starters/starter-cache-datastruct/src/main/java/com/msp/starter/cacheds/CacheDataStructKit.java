package com.msp.starter.cacheds;

import com.msp.cache.arc.ArcCache;
import com.msp.cache.clockpro.ClockProCache;
import com.msp.cache.lfu.LfuCache;
import com.msp.cache.negative.NegativeSentinelCache;
import com.msp.cache.refreshahead.RefreshAheadCache;
import com.msp.cache.s3fifo.S3FifoCache;
import com.msp.cache.swr.StaleWhileRevalidateCache;
import com.msp.cache.twoqueue.TwoQueueCache;
import com.msp.cache.writebehind.WriteBehindCache;
import com.msp.cache.writethrough.WriteThroughCache;
import com.msp.cache.writethrough.WriteThroughStore;
import com.msp.cache.wtinylfu.WTinyLfuCache;
import com.msp.cache.xfetch.XFetchCache;
import com.msp.ds.fenwick.FenwickTree;
import com.msp.ds.rangeset.Range;
import com.msp.ds.rangeset.RangeSet;
import com.msp.cache.prefixinv.PrefixTrieInvalidationCache;
import com.msp.cache.taginv.TagInvalidationCache;
import com.msp.cache.tiered.TieredL1L2CacheBridge;
import com.msp.cache.ttljitter.TtlJitterCache;
import com.msp.cache.weightbounded.WeightBoundedCache;
import com.msp.ds.unionfind.DisjointSet;

import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * Unified Facade Kit for {@code starter-cache-datastruct}.
 * <p>
 * Aggregates 15 zero-dependency Java 21 caching and data-structure skills:
 * <ul>
 *     <li>{@link S3FifoCache}: S3-FIFO (Small 10% + Main 90% + Ghost) scan-resistant cache eviction</li>
 *     <li>{@link LfuCache}: Strict O(1) LFU cache with LRU tie-breaker</li>
 *     <li>{@link DisjointSet}: Generic Union-Find with path compression &amp; union-by-rank</li>
 *     <li>{@link FenwickTree}: O(log N) Binary Indexed Tree with range sums &amp; lower-bound search</li>
 *     <li>{@link RangeSet}: Coalescing interval set for continuous and discrete domains</li>
 *     <li>{@link WTinyLfuCache}: Caffeine-inspired W-TinyLFU (Window LRU + 4-bit Count-Min Sketch + SLRU)</li>
 *     <li>{@link ArcCache}: Adaptive Replacement Cache (ARC) dynamically balancing recency &amp; frequency</li>
 *     <li>{@link TwoQueueCache}: 2Q scan-resistant cache (A1in FIFO + A1out ghost + Am LRU)</li>
 *     <li>{@link ClockProCache}: Circular-hand CLOCK-Pro cache tracking hot/cold reference bits</li>
 *     <li>{@link WriteBehindCache}: Coalescing write-behind cache merging dirty mutations into batched flushes</li>
 *     <li>{@link WriteThroughCache}: Synchronous write-through + coalesced read-through cache with TTL &amp; LRU</li>
 *     <li>{@link RefreshAheadCache}: Asynchronous refresh-ahead cache proactively reloading hot keys before expiry</li>
 *     <li>{@link StaleWhileRevalidateCache}: RFC 5861 stale-while-revalidate &amp; stale-if-error resilient cache</li>
 *     <li>{@link XFetchCache}: Vattani et al. XFetch probabilistic early expiration stampede preventer</li>
 *     <li>{@link NegativeSentinelCache}: DB cache penetration defense caching null/absent lookups with short negative TTL</li>
 * </ul>
 */
public final class CacheDataStructKit {

    private CacheDataStructKit() {
    }

    // --- 1. S3-FIFO Scan-Resistant Cache ---

    public static <K, V> S3FifoCache<K, V> newS3FifoCache(int capacity) {
        return new S3FifoCache<>(capacity);
    }

    public static <K, V> S3FifoCache<K, V> newS3FifoCache(int capacity, double smallRatio) {
        return new S3FifoCache<>(capacity, smallRatio);
    }

    // --- 2. Strict O(1) LFU Cache ---

    public static <K, V> LfuCache<K, V> newLfuCache(int capacity) {
        return new LfuCache<>(capacity);
    }

    // --- 3. Disjoint Set Union-Find ---

    public static <T> DisjointSet<T> newDisjointSet() {
        return new DisjointSet<>();
    }

    public static <T> DisjointSet<T> newDisjointSet(Collection<? extends T> elements) {
        return new DisjointSet<>(elements);
    }

    // --- 4. Fenwick Tree (Binary Indexed Tree) ---

    public static FenwickTree newFenwickTree(int size) {
        return new FenwickTree(size);
    }

    public static FenwickTree fenwickTreeOf(long... initialValues) {
        return FenwickTree.of(initialValues);
    }

    // --- 5. Coalescing RangeSet ---

    public static <T extends Comparable<T>> RangeSet<T> newRangeSet() {
        return new RangeSet<>();
    }

    public static RangeSet<Integer> newIntegerRangeSet() {
        return RangeSet.forIntegers();
    }

    public static RangeSet<Long> newLongRangeSet() {
        return RangeSet.forLongs();
    }

    public static <T extends Comparable<T>> Range<T> closedRange(T start, T end) {
        return Range.closed(start, end);
    }

    // --- 6. W-TinyLFU Cache (Batch 2) ---

    public static <K, V> WTinyLfuCache<K, V> newWTinyLfuCache(int capacity) {
        return new WTinyLfuCache<>(capacity);
    }

    public static <K, V> WTinyLfuCache<K, V> newWTinyLfuCache(int capacity, double windowRatio, double protectedRatio) {
        return new WTinyLfuCache<>(capacity, windowRatio, protectedRatio);
    }

    // --- 7. Adaptive Replacement Cache (ARC) ---

    public static <K, V> ArcCache<K, V> newArcCache(int capacity) {
        return new ArcCache<>(capacity);
    }

    // --- 8. 2Q Scan-Resistant Cache ---

    public static <K, V> TwoQueueCache<K, V> newTwoQueueCache(int capacity) {
        return new TwoQueueCache<>(capacity);
    }

    public static <K, V> TwoQueueCache<K, V> newTwoQueueCache(int capacity, double kinRatio, double koutRatio) {
        return new TwoQueueCache<>(capacity, kinRatio, koutRatio);
    }

    // --- 9. CLOCK-Pro Cache ---

    public static <K, V> ClockProCache<K, V> newClockProCache(int capacity) {
        return new ClockProCache<>(capacity);
    }

    // --- 10. Coalescing Write-Behind Cache ---

    public static <K, V> WriteBehindCache<K, V> newWriteBehindCache(
            int capacity,
            int batchThreshold,
            Consumer<Map<K, V>> batchWriter
    ) {
        return new WriteBehindCache<>(capacity, batchThreshold, batchWriter);
    }

    public static <K, V> WriteBehindCache<K, V> newWriteBehindCache(
            int capacity,
            int batchThreshold,
            Duration flushInterval,
            Clock clock,
            Consumer<Map<K, V>> batchWriter
    ) {
        return new WriteBehindCache<>(capacity, batchThreshold, flushInterval, clock, batchWriter);
    }

    // --- 11. Synchronous Write-Through + Coalesced Read-Through Cache (Batch 3) ---

    public static <K, V> WriteThroughCache<K, V> newWriteThroughCache(
            int maxSize,
            Duration ttl,
            WriteThroughStore<K, V> store
    ) {
        return new WriteThroughCache<>(maxSize, ttl, store);
    }

    public static <K, V> WriteThroughCache<K, V> newWriteThroughCache(
            int maxSize,
            Duration ttl,
            WriteThroughStore<K, V> store,
            Clock clock
    ) {
        return new WriteThroughCache<>(maxSize, ttl, store, clock);
    }

    // --- 12. Asynchronous Refresh-Ahead Cache ---

    public static <K, V> RefreshAheadCache<K, V> newRefreshAheadCache(
            int maxSize,
            Duration ttl,
            Duration refreshAheadWindow,
            Function<K, V> loader
    ) {
        return new RefreshAheadCache<>(maxSize, ttl, refreshAheadWindow, loader);
    }

    public static <K, V> RefreshAheadCache<K, V> newRefreshAheadCache(
            int maxSize,
            Duration ttl,
            Duration refreshAheadWindow,
            Function<K, V> loader,
            Executor executor,
            Clock clock
    ) {
        return new RefreshAheadCache<>(maxSize, ttl, refreshAheadWindow, loader, executor, clock);
    }

    // --- 13. RFC 5861 Stale-While-Revalidate / Stale-If-Error Cache ---

    public static <K, V> StaleWhileRevalidateCache<K, V> newStaleWhileRevalidateCache(
            int maxSize,
            Duration freshTtl,
            Duration staleWhileRevalidate,
            Duration staleIfError,
            Function<K, V> originLoader
    ) {
        return new StaleWhileRevalidateCache<>(maxSize, freshTtl, staleWhileRevalidate, staleIfError, originLoader);
    }

    public static <K, V> StaleWhileRevalidateCache<K, V> newStaleWhileRevalidateCache(
            int maxSize,
            Duration freshTtl,
            Duration staleWhileRevalidate,
            Duration staleIfError,
            Function<K, V> originLoader,
            Executor executor,
            Clock clock
    ) {
        return new StaleWhileRevalidateCache<>(
                maxSize, freshTtl, staleWhileRevalidate, staleIfError, originLoader, executor, clock);
    }

    // --- 14. XFetch Probabilistic Early Expiration Stampede Preventer ---

    public static <K, V> XFetchCache<K, V> newXFetchCache(int maxSize, Duration ttl) {
        return new XFetchCache<>(maxSize, ttl);
    }

    public static <K, V> XFetchCache<K, V> newXFetchCache(int maxSize, Duration ttl, double beta) {
        return new XFetchCache<>(maxSize, ttl, beta);
    }

    public static <K, V> XFetchCache<K, V> newXFetchCache(
            int maxSize,
            Duration ttl,
            double beta,
            Clock clock,
            DoubleSupplier randomSupplier
    ) {
        return new XFetchCache<>(maxSize, ttl, beta, clock, randomSupplier);
    }

    // --- 15. Negative Null-Sentinel Cache (Penetration Defense) ---

    public static <K, V> NegativeSentinelCache<K, V> newNegativeSentinelCache(
            int maxSize,
            Duration positiveTtl,
            Duration negativeTtl
    ) {
        return new NegativeSentinelCache<>(maxSize, positiveTtl, negativeTtl);
    }

    public static <K, V> NegativeSentinelCache<K, V> newNegativeSentinelCache(
            int maxSize,
            Duration positiveTtl,
            Duration negativeTtl,
            Clock clock
    ) {
        return new NegativeSentinelCache<>(maxSize, positiveTtl, negativeTtl, clock);
    }

    // --- 16. Tiered L1/L2 Cache Bridge (Batch 4) ---

    public static <K, V> TieredL1L2CacheBridge<K, V> newTieredL1L2Cache(int l1Capacity, TieredL1L2CacheBridge.BackingStore<K, V> l2Store) {
        return new TieredL1L2CacheBridge<>(l1Capacity, l2Store);
    }

    // --- 17. Tag-Based Invalidation Cache ---

    public static <K, V> TagInvalidationCache<K, V> newTagInvalidationCache() {
        return new TagInvalidationCache<>();
    }

    // --- 18. Prefix-Trie Invalidation Cache ---

    public static <V> PrefixTrieInvalidationCache<V> newPrefixTrieCache() {
        return new PrefixTrieInvalidationCache<>();
    }

    // --- 19. Weight/Byte-Bounded LRU Cache ---

    public static <K, V> WeightBoundedCache<K, V> newWeightBoundedCache(long maxWeight, ToLongFunction<V> weigher) {
        return new WeightBoundedCache<>(maxWeight, weigher);
    }

    // --- 20. TTL Jitter Avalanche-Guard Cache ---

    public static <K, V> TtlJitterCache<K, V> newTtlJitterCache(Duration baseTtl, double jitterRatio) {
        return new TtlJitterCache<>(baseTtl, jitterRatio);
    }

    // --- 21. Timing Wheel Expiring Map (Batch 5) ---

    public static <K, V> com.msp.cache.timingwheel.TimingWheelExpiringMap<K, V> newTimingWheelMap(int wheelSize) {
        return new com.msp.cache.timingwheel.TimingWheelExpiringMap<>(wheelSize);
    }

    // --- 22. Soft/Weak Reference Cache (Batch 5) ---

    public static <K, V> com.msp.cache.refpool.SoftWeakReferenceCache<K, V> newSoftReferenceCache() {
        return new com.msp.cache.refpool.SoftWeakReferenceCache<>(com.msp.cache.refpool.SoftWeakReferenceCache.Strength.SOFT);
    }

    // --- 23. In-Memory B+Tree (Batch 5) ---

    public static <K extends Comparable<K>, V> com.msp.ds.bplustree.InMemoryBPlusTree<K, V> newBPlusTree(int order) {
        return new com.msp.ds.bplustree.InMemoryBPlusTree<>(order);
    }

    // --- 24. Ordered SkipList (Batch 5) ---

    public static <K extends Comparable<K>, V> com.msp.ds.skiplist.OrderedSkipList<K, V> newOrderedSkipList(java.util.Random rng) {
        return new com.msp.ds.skiplist.OrderedSkipList<>(rng);
    }

    // --- 25. Randomized Treap (Batch 5) ---

    public static <K extends Comparable<K>> com.msp.ds.treap.RandomizedTreap<K> newRandomizedTreap(java.util.Random rng) {
        return new com.msp.ds.treap.RandomizedTreap<>(rng);
    }

    // --- 26. Order-Statistic AVL Tree (Batch 6) ---

    public static <K extends Comparable<K>> com.msp.ds.avltree.AvlRankedTree<K> newAvlRankedTree() {
        return new com.msp.ds.avltree.AvlRankedTree<>();
    }

    // --- 27. Lazy-Propagation Segment Tree (Batch 6) ---

    public static com.msp.ds.segtree.LazySegmentTree newLazySegmentTree(long[] initial) {
        return new com.msp.ds.segtree.LazySegmentTree(initial);
    }

    // --- 28. Mergeable Pairing Heap (Batch 6) ---

    public static <T extends Comparable<T>> com.msp.ds.pairingheap.PairingHeap<T> newPairingHeap() {
        return new com.msp.ds.pairingheap.PairingHeap<>();
    }

    // --- 29. Double-Ended Min-Max Heap (Batch 6) ---

    public static <T extends Comparable<T>> com.msp.ds.minmaxheap.MinMaxHeap<T> newMinMaxHeap() {
        return new com.msp.ds.minmaxheap.MinMaxHeap<>();
    }

    // --- 30. Indexed Priority Queue (Batch 6) ---

    public static <K, P extends Comparable<P>> com.msp.ds.indexedpq.IndexedPriorityQueue<K, P> newIndexedPriorityQueue() {
        return new com.msp.ds.indexedpq.IndexedPriorityQueue<>();
    }

    // --- 31. LRU Indexed Set (Batch 7) ---

    public static <E> com.msp.ds.lruset.LruIndexedSet<E> newLruIndexedSet(int maxCapacity) {
        return new com.msp.ds.lruset.LruIndexedSet<>(maxCapacity);
    }

    // --- 32. Bidirectional BiMap (Batch 7) ---

    public static <K, V> com.msp.ds.bimap.BidirectionalBiMap<K, V> newBiMap() {
        return new com.msp.ds.bimap.BidirectionalBiMap<>();
    }

    // --- 33. Indexed MultiMap (Batch 7) ---

    public static <K, V> com.msp.ds.multimap.IndexedMultiMap<K, V> newSetMultiMap() {
        return com.msp.ds.multimap.IndexedMultiMap.setMultiMap();
    }

    // --- 34. Sparse 2D Table (Batch 7) ---

    public static <R, C, V> com.msp.ds.sparsetable.SparseTable2D<R, C, V> newSparseTable2D() {
        return new com.msp.ds.sparsetable.SparseTable2D<>();
    }

    // --- 35. Non-Overlapping RangeMap (Batch 7) ---

    public static <V> com.msp.ds.rangemap.NonOverlappingRangeMap<V> newRangeMap() {
        return new com.msp.ds.rangemap.NonOverlappingRangeMap<>();
    }

    // --- 36–40. Batch 8 Expansion ---

    public static com.msp.ds.rope.ImmutableRope newRope(String text) {
        return com.msp.ds.rope.ImmutableRope.of(text);
    }

    public static com.msp.ds.gapbuf.GapBufferTextEditor newGapBuffer(String initialText) {
        return new com.msp.ds.gapbuf.GapBufferTextEditor(initialText);
    }

    public static com.msp.ds.piecetable.PieceTableUndoBuffer newPieceTable(String initialText) {
        return new com.msp.ds.piecetable.PieceTableUndoBuffer(initialText);
    }

    public static <K, V> com.msp.ds.hamt.PersistentHamtMapLite<K, V> emptyPersistentMap() {
        return com.msp.ds.hamt.PersistentHamtMapLite.empty();
    }

    public static <E> com.msp.ds.evictingdeque.CircularEvictingDeque<E> newCircularEvictingDeque(int capacity) {
        return new com.msp.ds.evictingdeque.CircularEvictingDeque<>(capacity);
    }

    // --- 41–45. Batch 9 Expansion ---

    public static void radixSortInts(int[] arr) {
        com.msp.ds.radixsort.FastRadixSorter.sortInts(arr);
    }

    public static void radixSortLongs(long[] arr) {
        com.msp.ds.radixsort.FastRadixSorter.sortLongs(arr);
    }

    public static <T> java.util.List<T> timSortCopy(java.util.List<T> input, java.util.Comparator<? super T> comparator) {
        return com.msp.ds.timsort.RunOptimizedTimSorter.sortedCopy(input, comparator);
    }

    public static com.msp.ds.intmap.PrimitiveIntOpenHashMap newPrimitiveIntHashMap() {
        return new com.msp.ds.intmap.PrimitiveIntOpenHashMap();
    }

    public static com.msp.ds.rankselect.CompactRankSelectBitSet newRankSelectBitSet(int length, int... setIndices) {
        return com.msp.ds.rankselect.CompactRankSelectBitSet.fromBitIndices(length, setIndices);
    }

    public static <V> com.msp.ds.art.AdaptiveRadixTree<V> newAdaptiveRadixTree() {
        return new com.msp.ds.art.AdaptiveRadixTree<>();
    }

    // --- 46–50. Batch 10 Expansion ---

    public static com.msp.ds.bloomskip.BloomBlockSkipIndex newBloomBlockSkipIndex(int bitsPerBlock, int numHashes) {
        return new com.msp.ds.bloomskip.BloomBlockSkipIndex(bitsPerBlock, numHashes);
    }

    public static byte[] encodeDeltaVarintPostings(int[] sortedDocIds) {
        return com.msp.ds.postings.CompressedPostingListEngine.encodeDeltaVarint(sortedDocIds);
    }

    public static int[] decodeDeltaVarintPostings(byte[] encoded) {
        return com.msp.ds.postings.CompressedPostingListEngine.decodeDeltaVarint(encoded);
    }

    public static com.msp.ds.slabarena.ByteSlabArenaAllocator newByteSlabArena(int capacityBytes) {
        return new com.msp.ds.slabarena.ByteSlabArenaAllocator(capacityBytes);
    }

    public static com.msp.ds.interner.BoundedStringInterner newBoundedStringInterner(int maxEntries) {
        return new com.msp.ds.interner.BoundedStringInterner(maxEntries);
    }

    public static <V> com.msp.ds.pathtrie.WildcardPathTrieIndex<V> newWildcardPathTrie() {
        return new com.msp.ds.pathtrie.WildcardPathTrieIndex<>();
    }
}
