# ⚡ starter-resilience-flow

> **Resilience & Traffic Flow Starter Bundle — TCP AIMD Adaptive Concurrency Limiter, AWS Decorrelated Jitter Backoff, Fencing Token Lock Manager, Google Jump Consistent Hasher, and Rendezvous (HRW) Distributed Node Selector**

Zero-dependency Java 21 domain starter aggregating 10 single-purpose concurrency, distributed lock, resilience, consistent hashing, AQM, capacity estimation, and fair scheduling modules behind the unified `ResilienceFlowKit` facade.

## Included Modules

### Batch 1 (Core Resilience & Consistent Hashing)
- `skill-conc-aimd-concurrency-limiter` — TCP AIMD (Additive Increase / Multiplicative Decrease) adaptive concurrency limiter with `AutoCloseable` permits and RTT congestion detection
- `skill-conc-retry-decorrelated-jitter` — AWS Decorrelated Jitter (`sleep = min(cap, random_between(base, prev * 3))`) plus `FULL` and `EQUAL` jitter comparison modes with seedable PRNG
- `skill-conc-fencing-token-lock-manager` — Keyed lock manager issuing strictly monotonically increasing 64-bit fencing tokens (`FencingLease`) + resource-side stale-token guard (`FencingTokenGuard`)
- `skill-conc-jump-consistent-hasher` — Google Jump Consistent Hash (`O(ln N)` time, `O(1)` memory) with `FNV1A_64` and `SHA256_64` string key wrappers
- `skill-conc-rendezvous-hrw-hasher` — Rendezvous (Highest Random Weight / HRW) stateless distributed node selector with top-N replicas, dynamic add/remove, and logarithmic weighted nodes

### Batch 2 (Adaptive Queue Control, Capacity Estimation & Fair Scheduling)
- `skill-conc-gradient2-concurrency-limiter` — Netflix Gradient2 adaptive concurrency limiter comparing short-window RTT vs long-window EWMA RTT (`gradient = max(0.5, min(1.0, longRtt / shortRtt))`)
- `skill-conc-codel-queue-dropper` — CoDel (Controlled Delay, RFC 8289) AQM queue sojourn-time overload dropper with injectable monotonic clock
- `skill-conc-little-law-capacity-estimator` — Little's Law (`L = lambda * W`) stateless & rolling-window concurrency, thread-pool sizing, and queue capacity estimator with safety headroom
- `skill-conc-weighted-fair-queue-scheduler` — Multi-tenant Weighted Fair Queueing (WFQ) virtual finish-time scheduler ensuring proportional fairness without idle-credit hoarding
- `skill-conc-deficit-round-robin-scheduler` — Deficit Round-Robin (DRR) scheduler handling variable-cost tasks across flows using per-flow quantum and deficit counters

## Gradle Dependency
```groovy
dependencies {
    implementation 'com.msp:starter-resilience-flow:2.0.0'
}
```

### JitPack
```groovy
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.rlaguswls13.multi-skill-plugin:starter-resilience-flow:2.0.0'
}
```

## Quick Start (`ResilienceFlowKit`)
```java
import com.msp.conc.aimd.AimdConcurrencyLimiter;
import com.msp.conc.decorrelatedjitter.DecorrelatedJitterBackoff;
import com.msp.conc.fencinglock.FencingLease;
import com.msp.conc.fencinglock.FencingLockManager;
import com.msp.conc.fencinglock.FencingTokenGuard;
import com.msp.conc.hrwhash.RendezvousHasher;
import com.msp.conc.hrwhash.WeightedNode;
import com.msp.starter.resilienceflow.ResilienceFlowKit;

import java.time.Duration;
import java.util.List;

// 1. TCP AIMD Adaptive Concurrency Limiter
AimdConcurrencyLimiter limiter = ResilienceFlowKit.aimdLimiter(
        2, 64, 16, 0.8, Duration.ofMillis(150));
limiter.tryAcquire().ifPresent(permit -> {
    try (permit) {
        callDownstreamService();
        permit.onSuccess(); // +1 if RTT <= 150ms, *0.8 if RTT > 150ms
    } catch (RuntimeException ex) {
        permit.onDrop();    // multiplicative backoff (*0.8)
        throw ex;
    }
});

// 2. AWS Decorrelated Jitter Retry Backoff
DecorrelatedJitterBackoff.BackoffSession retry =
        ResilienceFlowKit.decorrelatedJitter(100L, 10_000L).newSession();
Duration sleep1 = retry.nextDelay();
Duration sleep2 = retry.nextDelay();

// 3. Fencing Token Lock Manager & Resource-Side Stale Guard
FencingLockManager lockManager = ResilienceFlowKit.fencingLockManager();
FencingTokenGuard guard = ResilienceFlowKit.fencingTokenGuard();
try (FencingLease lease = lockManager.acquire("ledger-account-42", Duration.ofSeconds(10))) {
    if (guard.validateAndAdvance("ledger-account-42", lease.token())) {
        commitLedgerWrite(lease.token());
    }
}

// 4. Google Jump Consistent Hash
int shardIndex = ResilienceFlowKit.jumpHash("tenant-acme:order-901", 16);

// 5. Rendezvous (HRW) Weighted Replica Selector
RendezvousHasher cluster = ResilienceFlowKit.weightedRendezvousHasher(List.of(
        WeightedNode.of("cache-seoul", 2.0),
        WeightedNode.of("cache-tokyo", 1.5),
        WeightedNode.of("cache-singapore", 1.0)
));
List<String> replicas = cluster.selectTopN("session-7712", 2);

// --- Batch 2 Skills ---

// 6. Netflix Gradient2 Adaptive Concurrency Limiter
var gradient2 = ResilienceFlowKit.gradient2Limiter(2, 100, 20);
gradient2.tryAcquire().ifPresent(permit -> {
    try (permit) {
        callDownstreamService();
        permit.onSuccess();
    } catch (RuntimeException ex) {
        permit.onDrop();
        throw ex;
    }
});

// 7. CoDel (Controlled Delay) AQM Queue Dropper
var codel = ResilienceFlowKit.<String>codelQueueDropper(
        Duration.ofMillis(5), Duration.ofMillis(100), 512);
codel.enqueue("order-event-101");
codel.dequeue().ifPresent(this::processEvent);

// 8. Little's Law Capacity & Thread-Pool Estimator
var capacity = ResilienceFlowKit.estimateCapacity(250.0, Duration.ofMillis(40), 1.25);
int poolSize = capacity.recommendedThreadPoolSize();

// 9. Multi-Tenant Weighted Fair Queueing (WFQ) Scheduler
var wfq = ResilienceFlowKit.<String>weightedFairQueueScheduler();
wfq.registerFlow("enterprise", 3.0);
wfq.registerFlow("standard", 1.0);
wfq.enqueue("enterprise", "task-e1");
wfq.enqueue("standard", "task-s1");
String nextFairTask = wfq.poll().orElseThrow();

// 10. Deficit Round-Robin (DRR) Variable-Cost Scheduler
var drr = ResilienceFlowKit.<String>deficitRoundRobinScheduler();
drr.registerFlow("tenant-a", 1024);
drr.registerFlow("tenant-b", 512);
drr.enqueue("tenant-a", "payload-a", 600);
drr.enqueue("tenant-b", "payload-b", 400);
String nextDrrTask = drr.poll().orElseThrow();
```

## Standalone JAR Extraction Guide
Each skill can also be built and dropped into any Java 21 project as a standalone zero-dependency `.jar`:
```powershell
.\gradlew.bat :modules:skill-conc-aimd-concurrency-limiter:jar
.\gradlew.bat :modules:skill-conc-retry-decorrelated-jitter:jar
.\gradlew.bat :modules:skill-conc-fencing-token-lock-manager:jar
.\gradlew.bat :modules:skill-conc-jump-consistent-hasher:jar
.\gradlew.bat :modules:skill-conc-rendezvous-hrw-hasher:jar
.\gradlew.bat :modules:skill-conc-gradient2-concurrency-limiter:jar
.\gradlew.bat :modules:skill-conc-codel-queue-dropper:jar
.\gradlew.bat :modules:skill-conc-little-law-capacity-estimator:jar
.\gradlew.bat :modules:skill-conc-weighted-fair-queue-scheduler:jar
.\gradlew.bat :modules:skill-conc-deficit-round-robin-scheduler:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.
