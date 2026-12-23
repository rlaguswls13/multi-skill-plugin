# ⚡ starter-cache-datastruct

> **Caching, Memory Management, Indexing & Data Structures Starter Bundle (15 Modules) — Eviction Engines, Indexing Data Structures, Write-Behind/Write-Through, Refresh-Ahead, SWR, XFetch & Negative Sentinel**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose caching and indexing data-structure modules behind the unified `CacheDataStructKit` facade.

## Included Modules
- `skill-cache-s3-fifo-eviction` — S3-FIFO (Small 10% + Main 90% + Ghost queue) scan-resistant cache eviction engine with hit/miss/eviction/promotion stats
- `skill-cache-lfu-o1-frequency-list` — Strict O(1) LFU cache with LRU tie-breaker using doubly-linked frequency buckets
- `skill-ds-disjoint-set-union-find` — Generic Disjoint Set Union (Union-Find) with iterative path compression and union-by-rank
- `skill-ds-fenwick-binary-indexed-tree` — O(log N) Fenwick Tree (Binary Indexed Tree) with point add/set, prefix/range sum, and binary-lifting `lowerBound`
- `skill-ds-range-set-coalescing` — Coalescing `RangeSet<T>` merging overlapping/adjacent intervals with O(log N) lookup and clean splitting removal

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-cache-datastruct:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-cache-datastruct:2.0.0'
}
```

## Quick Start (`CacheDataStructKit`)
```java
import com.msp.cache.lfu.LfuCache;
import com.msp.cache.s3fifo.S3FifoCache;
import com.msp.ds.fenwick.FenwickTree;
import com.msp.ds.rangeset.RangeSet;
import com.msp.ds.unionfind.DisjointSet;
import com.msp.starter.cacheds.CacheDataStructKit;

import java.util.List;

// 1. S3-FIFO Scan-Resistant Cache (10% Small + 90% Main + Ghost)
S3FifoCache<String, String> s3 = CacheDataStructKit.newS3FifoCache(100);
s3.put("hot-key", "payload");
s3.get("hot-key"); // frequency bumped -> promoted to Main on Small eviction

// 2. Strict O(1) LFU Cache (LRU tie-breaker)
LfuCache<String, Integer> lfu = CacheDataStructKit.newLfuCache(50);
lfu.put("item-1", 42);
lfu.get("item-1"); // freq=2 in O(1)

// 3. Generic Disjoint Set Union-Find
DisjointSet<String> dsu = CacheDataStructKit.newDisjointSet(List.of("A", "B", "C", "D"));
dsu.union("A", "B");
boolean sameGroup = dsu.connected("A", "B"); // true
int size = dsu.componentSize("A"); // 2

// 4. O(log N) Fenwick Tree (Binary Indexed Tree)
FenwickTree bit = CacheDataStructKit.fenwickTreeOf(2, 0, 3, 5, 1);
long sum = bit.rangeSum(1, 3); // 8
int idx = bit.lowerBound(6);   // 3 (smallest index with prefixSum >= 6)

// 5. Coalescing RangeSet (Discrete Integer or Continuous Comparable)
RangeSet<Integer> ports = CacheDataStructKit.newIntegerRangeSet();
ports.add(8000, 8010);
ports.add(8011, 8020); // coalesces into [8000, 8020]
ports.remove(8005, 8015); // splits into [8000, 8004] and [8016, 8020]
boolean open = ports.contains(8016); // true
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-cache-s3-fifo-eviction:jar
.\gradlew.bat :modules:skill-cache-lfu-o1-frequency-list:jar
.\gradlew.bat :modules:skill-ds-disjoint-set-union-find:jar
.\gradlew.bat :modules:skill-ds-fenwick-binary-indexed-tree:jar
.\gradlew.bat :modules:skill-ds-range-set-coalescing:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.


---

## Batch 2 — Advanced Eviction & Write-Behind Modules (+5 Modules, 10 Total)

### Included Batch 2 Modules
- `skill-cache-w-tinylfu-eviction` — Caffeine-inspired W-TinyLFU cache (Window LRU + 4-bit Count-Min Sketch frequency admission filter with periodic halving/reset + Probation/Protected SLRU)
- `skill-cache-arc-adaptive-replacement` — Adaptive Replacement Cache (ARC) dynamically balancing recency (`T1`/`B1`) and frequency (`T2`/`B2`) via adaptive split target `p`
- `skill-cache-two-queue-2q-eviction` — 2Q scan-resistant cache (`A1in` FIFO, `A1out` ghost FIFO, `Am` LRU) promoting keys to `Am` only upon second access
- `skill-cache-clock-pro-eviction` — Low-overhead circular hand CLOCK-Pro (Second-Chance Pro) cache tracking hot/cold reference bits and eviction stats
- `skill-cache-write-behind-coalescing` — Coalescing Write-Behind cache merging multiple dirty writes per key into batched flushes (`flush()`, `flushIfNeeded()`, `AutoCloseable`) with dirty & coalescing metrics

### Batch 2 Quick Start (`CacheDataStructKit`)
```java
import com.msp.cache.arc.ArcCache;
import com.msp.cache.clockpro.ClockProCache;
import com.msp.cache.twoqueue.TwoQueueCache;
import com.msp.cache.writebehind.WriteBehindCache;
import com.msp.cache.wtinylfu.WTinyLfuCache;
import com.msp.starter.cacheds.CacheDataStructKit;

import java.util.HashMap;
import java.util.Map;

// 6. W-TinyLFU (Window LRU + 4-bit Count-Min Sketch + SLRU)
WTinyLfuCache<String, String> wTiny = CacheDataStructKit.newWTinyLfuCache(1_000);
wTiny.put("hot-key", "value");
wTiny.get("hot-key");

// 7. Adaptive Replacement Cache (ARC)
ArcCache<String, String> arc = CacheDataStructKit.newArcCache(512);
arc.put("page-1", "data");
arc.get("page-1"); // promoted to T2; ghost hits in B1/B2 adapt targetP

// 8. 2Q Scan-Resistant Cache
TwoQueueCache<String, String> twoQ = CacheDataStructKit.newTwoQueueCache(512);
twoQ.put("item", "v1");
twoQ.get("item"); // promoted from A1in -> Am

// 9. Circular-Hand CLOCK-Pro Cache
ClockProCache<String, String> clockPro = CacheDataStructKit.newClockProCache(512);
clockPro.put("block-1", "bytes");
clockPro.get("block-1"); // sets reference bit with zero list mutation

// 10. Coalescing Write-Behind Cache (AutoCloseable)
Map<String, Integer> backingStore = new HashMap<>();
try (WriteBehindCache<String, Integer> wb = CacheDataStructKit.newWriteBehindCache(256, 50, backingStore::putAll)) {
    wb.put("counter", 1);
    wb.put("counter", 2);
    wb.put("counter", 3); // coalesced into a single pending write (counter -> 3)
} // auto-flushed on close()
```

### Batch 2 Standalone JAR Extraction
```powershell
.\gradlew.bat :modules:skill-cache-w-tinylfu-eviction:jar
.\gradlew.bat :modules:skill-cache-arc-adaptive-replacement:jar
.\gradlew.bat :modules:skill-cache-two-queue-2q-eviction:jar
.\gradlew.bat :modules:skill-cache-clock-pro-eviction:jar
.\gradlew.bat :modules:skill-cache-write-behind-coalescing:jar
```


---

## Batch 3 — Resilient Loading, Stampede & Penetration Defense (+5 Modules, 15 Total)

### Included Batch 3 Modules
- `skill-cache-write-through-loader` — Synchronous Write-Through (`put`/`remove` persist to `WriteThroughStore` first) + coalesced Read-Through auto-loading cache with TTL, LRU eviction, injectable `Clock`, and hit/miss/write/coalescing stats
- `skill-cache-refresh-ahead-async` — Asynchronous Refresh-Ahead cache serving cached values immediately while proactively refreshing keys entering the pre-expiry window with per-key deduplication, injectable `Clock` & `Executor`, and `AutoCloseable`
- `skill-cache-stale-while-revalidate` — RFC 5861 `stale-while-revalidate` & `stale-if-error` cache serving stale entries immediately during background revalidation or origin outage, exposing `SwrState` (`FRESH`, `STALE_REVALIDATING`, `STALE_ON_ERROR`, `LOADED`)
- `skill-cache-stampede-probabilistic-xfetch` — Vattani et al. (VLDB 2015) XFetch optimal probabilistic early expiration (`now - delta * beta * ln(rand) >= expiry`) with per-key compute duration `delta` tracking, injectable `Clock` & `DoubleSupplier` RNG
- `skill-cache-negative-null-sentinel` — DB cache penetration defense storing absent/null lookup results via an internal sentinel with shorter `negativeTtl` vs `positiveTtl`, explicit `invalidate`, and positive/negative hit metrics

### Batch 3 Quick Start (`CacheDataStructKit`)
```java
import com.msp.cache.negative.NegativeSentinelCache;
import com.msp.cache.refreshahead.RefreshAheadCache;
import com.msp.cache.swr.StaleWhileRevalidateCache;
import com.msp.cache.swr.SwrLookupResult;
import com.msp.cache.writethrough.WriteThroughCache;
import com.msp.cache.writethrough.WriteThroughStore;
import com.msp.cache.xfetch.XFetchCache;
import com.msp.starter.cacheds.CacheDataStructKit;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

// 11. Synchronous Write-Through + Coalesced Read-Through Cache
Map<String, String> db = new ConcurrentHashMap<>();
WriteThroughCache<String, String> wt = CacheDataStructKit.newWriteThroughCache(
        1_000, Duration.ofMinutes(5),
        WriteThroughStore.of(k -> Optional.ofNullable(db.get(k)), db::put, db::remove));
wt.put("order:1", "PAID"); // synchronously persisted to db + cached

// 12. Asynchronous Refresh-Ahead Cache (AutoCloseable)
try (RefreshAheadCache<String, String> ra = CacheDataStructKit.newRefreshAheadCache(
        1_000, Duration.ofSeconds(60), Duration.ofSeconds(15), key -> fetchFromOrigin(key))) {
    Optional<String> val = ra.get("hot-config"); // returns immediately; refreshes async when < 15s left
}

// 13. RFC 5861 Stale-While-Revalidate / Stale-If-Error Cache (AutoCloseable)
try (StaleWhileRevalidateCache<String, String> swr = CacheDataStructKit.newStaleWhileRevalidateCache(
        1_000, Duration.ofSeconds(30), Duration.ofSeconds(60), Duration.ofMinutes(10), key -> fetchCatalog(key))) {
    SwrLookupResult<String> result = swr.getWithState("catalog:top");
    // result.state() -> LOADED | FRESH | STALE_REVALIDATING | STALE_ON_ERROR
}

// 14. XFetch Probabilistic Early Expiration Stampede Preventer
XFetchCache<String, String> xfetch = CacheDataStructKit.newXFetchCache(1_000, Duration.ofMinutes(5), 1.0);
String report = xfetch.get("daily-kpi", key -> computeExpensiveReport(key));

// 15. Negative Null-Sentinel Cache (DB Penetration Defense)
NegativeSentinelCache<String, String> neg = CacheDataStructKit.newNegativeSentinelCache(
        5_000, Duration.ofMinutes(10), Duration.ofSeconds(30));
Optional<String> user = neg.get("user:999999", key -> findUserInDb(key));
// Missing IDs are cached as NULL_SENTINEL for 30s so repeated probes do not hit DB
```

### Batch 3 Standalone JAR Extraction
```powershell
.\gradlew.bat :modules:skill-cache-write-through-loader:jar
.\gradlew.bat :modules:skill-cache-refresh-ahead-async:jar
.\gradlew.bat :modules:skill-cache-stale-while-revalidate:jar
.\gradlew.bat :modules:skill-cache-stampede-probabilistic-xfetch:jar
.\gradlew.bat :modules:skill-cache-negative-null-sentinel:jar
```

---

## Batch 4 Expansion (20 Modules Total)

| # | Module | Key Class | Capability |
|---|---|---|---|
| 16 | `skill-cache-tiered-l1-l2-bridge` | `TieredL1L2CacheBridge` | Multi-tier L1 LRU + L2 backing store bridge with read promotion |
| 17 | `skill-cache-tag-based-invalidation` | `TagInvalidationCache` | Multi-tag indexed cache with O(k) cascading tag invalidation |
| 18 | `skill-cache-prefix-trie-invalidation` | `PrefixTrieInvalidationCache` | Prefix-trie indexed cache for hierarchical namespace prefix invalidation |
| 19 | `skill-cache-weight-byte-bounded` | `WeightBoundedCache` | Byte/weight-bounded LRU cache enforcing strict memory budgets |
| 20 | `skill-cache-ttl-jitter-avalanche-guard` | `TtlJitterCache` | Cache avalanche guard with randomized bounded TTL jitter |


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-cache-expiring-map-timing-wheel` | `TimingWheelExpiringMap` | 해시드 타이밍 휠 기반 O(1) 만료 맵 |
| 22 | `skill-cache-soft-weak-reference-pool` | `SoftWeakReferenceCache` | GC 반응형 Soft/Weak Reference + ReferenceQueue 캐시 |
| 23 | `skill-ds-bplus-tree-in-memory` | `InMemoryBPlusTree` | 리프 연결 범위 검색 지원 인메모리 B+Tree |
| 24 | `skill-ds-skiplist-concurrent-ordered` | `OrderedSkipList` | 확률적 레벨 정렬 SkipList |
| 25 | `skill-ds-treap-randomized-bst` | `RandomizedTreap` | 랜덤 우선순위 균형 이진 탐색 트리(Treap, k-th 순서통계) |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-ds-avl-balanced-tree-ranked`: O(log n) 삽입·순위·k번째 원소 조회 지원 Order-Statistic AVL 트리 (`CacheDataStructKit.newAvlRankedTree()`)
- `skill-ds-segment-tree-lazy-prop`: 지연 전파(Lazy Propagation) 구간 합/갱신 세그먼트 트리 (`CacheDataStructKit.newLazySegmentTree()`)
- `skill-ds-fibonacci-pairing-heap`: O(1) 삽입·병합(Meld) 지원 페어링 힙 (`CacheDataStructKit.newPairingHeap()`)
- `skill-ds-min-max-double-ended-heap`: O(1) 최소/최대 조회 및 O(log n) 양방향 추출 Min-Max 힙 (`CacheDataStructKit.newMinMaxHeap()`)
- `skill-ds-indexed-priority-queue`: O(log n) 키 우선순위 동적 갱신·삭제 지원 인덱싱 우선순위 큐 (`CacheDataStructKit.newIndexedPriorityQueue()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-ds-lru-indexed-set`: `CacheDataStructKit.newLruIndexedSet(cap)` — 순서 유지·O(1) 승격/축출 경량 LRU Set
- `skill-ds-bimap-bidirectional-lookup`: `CacheDataStructKit.newBiMap()` — 1:1 양방향 O(1) 키↔값 조회 BiMap
- `skill-ds-multimap-indexed-collection`: `CacheDataStructKit.newSetMultiMap()` — 키당 다중 값(List/Set) 경량 MultiMap
- `skill-ds-table-2d-sparse-matrix-map`: `CacheDataStructKit.newSparseTable2D()` — 행·열 2키 기반 희소 테이블 맵
- `skill-ds-range-map-non-overlapping`: `CacheDataStructKit.newRangeMap()` — 구간(`[a, b)` → 값) 분할·병합 지원 RangeMap


## Batch 8 Expansion (Modules #36–#40)
- `skill-ds-rope-immutable-string`: `CacheDataStructKit.newRope(text)` — 대용량 텍스트 불변 이진 트리 Rope 자료구조
- `skill-ds-gap-buffer-text-editor`: `CacheDataStructKit.newGapBuffer(text)` — 커서 주변 O(1) 고속 편집 Gap Buffer
- `skill-ds-piece-table-undo-buffer`: `CacheDataStructKit.newPieceTable(text)` — 불변 원본+추가 버퍼 Undo/Redo Piece Table
- `skill-ds-persistent-hamt-map-lite`: `CacheDataStructKit.emptyPersistentMap()` — 구조 공유 불변 Persistent HAMT Map
- `skill-ds-circular-evicting-deque`: `CacheDataStructKit.newCircularEvictingDeque(cap)` — 고정 용량 자동 축출 원형 덱

## Batch 9 Expansion (Modules #41–#45)
- `skill-ds-radix-sort-int-long-fast`: `CacheDataStructKit.radixSortInts(a)` / `radixSortLongs(a)` — 부호 있는 `int[]`/`long[]` O(N) LSD 기수 정렬
- `skill-ds-timsort-custom-comparator`: `CacheDataStructKit.timSortCopy(list, cmp)` — 부분 정렬 최적화 안정 Run 병합 TimSort
- `skill-ds-primitive-int-open-hashmap`: `CacheDataStructKit.newPrimitiveIntHashMap()` — Zero-Boxing 오픈 어드레싱 `int→int` 해시맵
- `skill-ds-compact-bitset-rank-select`: `CacheDataStructKit.newRankSelectBitSet(len, bits...)` — O(1) `rank1` / O(log W) `select1` 압축 비트벡터
- `skill-ds-art-adaptive-radix-tree`: `CacheDataStructKit.newAdaptiveRadixTree()` — 경로 압축 Adaptive Radix Tree(ART) 접두사 저장소

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-ds-bloom-index-block-skipper`: `CacheDataStructKit.newBloomBlockSkipIndex(bits, hashes)` — SSTable/컬럼 블록 스키핑 블룸 인덱스
- `skill-ds-inverted-posting-list-roaring`: `CacheDataStructKit.encodeDeltaVarintPostings(...)` — Delta-Varint 압축 포스팅 리스트·AND/OR 교합집합
- `skill-ds-object-slab-arena-allocator`: `CacheDataStructKit.newByteSlabArena(cap)` — Zero-GC 범프 포인터 바이트 슬랩 아레나 할당기
- `skill-ds-interner-string-dedup-pool`: `CacheDataStructKit.newBoundedStringInterner(max)` — LRU 유계 문자열 중복 제거 인턴 풀
- `skill-ds-trie-wildcard-path-index`: `CacheDataStructKit.newWildcardPathTrie()` — `*`/`**` 와일드카드 지원 경로 세그먼트 트라이
