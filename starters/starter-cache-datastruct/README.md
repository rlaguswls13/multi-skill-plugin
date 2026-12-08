# ⚡ starter-cache-datastruct

> **Caching, Memory Management, Indexing & Data Structures Starter Bundle — S3-FIFO Cache, O(1) LFU Cache, Disjoint Set Union-Find, Fenwick Tree (BIT), and Coalescing RangeSet**

Zero-dependency Java 21 domain starter aggregating 5 single-purpose caching and indexing data-structure modules behind the unified `CacheDataStructKit` facade.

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
