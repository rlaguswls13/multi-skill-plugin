# ⚡ starter-resilience-flow

> **Resilience & Traffic Flow Starter Bundle — TCP AIMD Adaptive Concurrency Limiter, AWS Decorrelated Jitter Backoff, Fencing Token Lock Manager, Google Jump Consistent Hasher, and Rendezvous (HRW) Distributed Node Selector**

Zero-dependency Java 21 domain starter aggregating 15 single-purpose concurrency, distributed lock, resilience, consistent hashing, AQM, capacity estimation, fair scheduling, hierarchical shaping, burst credit, backpressure channel, lock-free ring sequencer, and virtual-thread actor modules behind the unified `ResilienceFlowKit` facade.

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

### Batch 3 (Hierarchical Shaping, Burst Credits, Backpressure Channels, Lock-Free Ring & Virtual Thread Actors)
- `skill-conc-hierarchical-token-bucket` — Parent-child Hierarchical Token Bucket (HTB) multi-tenant traffic shaper with guaranteed (CIR) + ceiling (PIR) rates, ancestor borrowing, and injectable nano-clock
- `skill-conc-quota-burst-credit-bucket` — AWS T-series style burst credit bucket accruing idle allowance up to max credit balance, spending credits during spikes, and falling back to baseline rate when depleted
- `skill-conc-backpressure-bounded-channel` — Go-channel style bounded backpressure message channel with blocking/timed/try send & receive, `close()` draining semantics, and `BLOCK` / `DROP_NEWEST` / `DROP_OLDEST` policies
- `skill-conc-disruptor-ring-sequencer-v2` — Lock-free multi-producer / multi-consumer power-of-two ring buffer sequencer with CAS claiming, generation-tracked availability buffer, and staged consumer sequence barriers
- `skill-conc-actor-mailbox-virtual-thread` — Java 21 Virtual Thread actor mailbox & `VirtualActorSystem` with strictly sequential per-actor message processing, `tell`/`ask` patterns, bounded capacity, supervision (`RESUME`/`STOP`), and clean graceful shutdown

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

// --- Batch 3 Skills ---

// 11. Hierarchical Token Bucket (HTB) Multi-Tenant Traffic Shaper
var htb = ResilienceFlowKit.hierarchicalTokenBucket(
        com.msp.conc.htb.HtbNodeConfig.root("global", 100.0, 100.0));
htb.addChild("global", new com.msp.conc.htb.HtbNodeConfig("tenant-a", 40.0, 80.0, 40.0, 80.0));
boolean allowed = htb.tryAcquire("tenant-a", 1.0);

// 12. AWS T-Series Style Quota Burst Credit Bucket
var creditBucket = ResilienceFlowKit.burstCreditBucket(10.0, 50.0, 100.0, 20.0);
var creditResult = creditBucket.acquireWithDetail(1.0);

// 13. Go-Channel Style Bounded Backpressure Channel
var channel = ResilienceFlowKit.<String>boundedChannel(64);
channel.send("event-1");
channel.close();
String drained = channel.receive().orElseThrow();

// 14. Lock-Free Multi-Producer / Multi-Consumer Ring Sequencer v2
var ring = ResilienceFlowKit.<String>ringSequencer(1024);
var consumerSeq = ring.newConsumerSequence();
var barrier = ring.newBarrier();
long seq = ring.publishEvent("order-created");
long available = barrier.waitFor(seq, Duration.ofSeconds(1));
String evt = ring.get(available);
consumerSeq.setRelease(available);

// 15. Java 21 Virtual Thread Actor Mailbox
try (var actor = ResilienceFlowKit.<String>actorMailbox("order-actor", 128, msg -> "ACK:" + msg)) {
    String reply = actor.<String>ask("order-42", Duration.ofSeconds(2)).join();
}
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
.\gradlew.bat :modules:skill-conc-hierarchical-token-bucket:jar
.\gradlew.bat :modules:skill-conc-quota-burst-credit-bucket:jar
.\gradlew.bat :modules:skill-conc-backpressure-bounded-channel:jar
.\gradlew.bat :modules:skill-conc-disruptor-ring-sequencer-v2:jar
.\gradlew.bat :modules:skill-conc-actor-mailbox-virtual-thread:jar
```
Built JAR artifacts are placed under `modules/<skill-name>/build/libs/<skill-name>-2.0.0.jar`.


---

## Batch 4 Extended Modules (16–20 — Total 20 Modules)
- `skill-conc-structured-scope-coordinator` (`com.msp.conc.scope`) — Virtual-Thread structured concurrency (`invokeAllFailFast`, `invokeAnyFirstSuccess`)
- `skill-conc-scatter-gather-quorum-runner` (`com.msp.conc.quorum`) — Scatter-Gather K-of-N quorum parallel runner
- `skill-conc-speculative-backup-requester` (`com.msp.conc.speculative`) — Hedged speculative backup request runner
- `skill-conc-circuit-breaker-count-window` (`com.msp.conc.cbcount`) — Count-window ring-buffer Circuit Breaker (`CLOSED`/`OPEN`/`HALF_OPEN`)
- `skill-conc-circuit-breaker-slow-call` (`com.msp.conc.cbslow`) — Slow-call duration threshold ratio Circuit Breaker


---

## Batch 5 확장 모듈 (+5개 → 총 25모듈 통합)

| # | 모듈명 | 핵심 클래스 | 주요 기능 |
| :---: | --- | --- | --- |
| 21 | `skill-conc-circuit-breaker-registry` | `CircuitBreakerRegistry` | 서비스별 명명된 서킷 브레이커 중앙 레지스트리 |
| 22 | `skill-conc-bulkhead-semaphore-isolation` | `SemaphoreBulkhead` | 세마포어 기반 동시성 격벽 격리기 |
| 23 | `skill-conc-bulkhead-threadpool-isolation` | `ThreadPoolBulkhead` | 바운드 큐 기반 전용 스레드풀 격벽 실행기 |
| 24 | `skill-conc-retry-budget-token-guard` | `RetryBudgetGuard` | 재시도 폭주 방지용 Retry Budget 토큰 가드 |
| 25 | `skill-conc-timeout-deadline-propagator` | `DeadlinePropagator` | 호출 체인 잔여 데드라인 전파 컨텍스트 |


## Batch 6 추가 모듈 (총 30개 모듈)
- `skill-conc-fallback-chain-orchestrator`: 예외 필터링·실행 이력 기반 다단계 폴백 체인 오케스트레이터 (`ResilienceFlowKit.fallbackChain()`)
- `skill-conc-coalescing-batch-loader`: DataLoader 스타일 키 중복 제거·요청 병합 배치 로더 (`ResilienceFlowKit.coalescingBatchLoader()`)
- `skill-conc-double-buffer-swapper`: 무잠금 읽기·원자적 스왑 더블 버퍼 스위처 (`ResilienceFlowKit.doubleBufferSwapper()`)
- `skill-conc-read-copy-update-rcu-holder`: 에포크 기반 RCU(Read-Copy-Update) 불변 스냅샷 홀더 (`ResilienceFlowKit.rcuHolder()`)
- `skill-conc-lock-free-treiber-stack`: `AtomicReference` CAS 기반 락프리 Treiber LIFO 스택 (`ResilienceFlowKit.treiberStack()`)

## Batch 7 Expansion (Modules #31–#35)
- `skill-conc-lock-free-ms-queue`: `ResilienceFlowKit.michaelScottQueue()` — Michael-Scott CAS 락프리 FIFO 큐
- `skill-conc-hazard-epoch-reclaimer-lite`: `ResilienceFlowKit.epochReclaimer()` — 에포크 기반 안전한 지연 리소스 회수기
- `skill-conc-lease-renewal-watchdog`: `ResilienceFlowKit.leaseRenewalWatchdog(clock)` — 임대(Lease) 기반 분산락 자동 갱신 워치독
- `skill-conc-keyed-reentrant-mutex-pool`: `ResilienceFlowKit.keyedMutexPool()` — 키별 참조 카운트 자동 정리 뮤텍스 풀
- `skill-conc-ordered-multi-lock-acquirer`: `ResilienceFlowKit.orderedMultiLockAcquirer()` — 키 정렬 데드락 차단 다중 락 획득기


## Batch 8 Expansion (Modules #36–#40)
- `skill-conc-phaser-stage-pipeline`: `ResilienceFlowKit.phaserStagePipeline()` — `Phaser` 기반 단계별 배리어 동기화 병렬 파이프라인
- `skill-conc-work-stealing-deque-lite`: `ResilienceFlowKit.workStealingDeque(cap)` — Chase-Lev 스타일 워크 스틸링 덱(Deque)
- `skill-conc-rate-limited-executor-service`: `ResilienceFlowKit.rateLimitedExecutor(...)` — TPS 제한 ExecutorService 데코레이터
- `skill-conc-priority-aging-work-queue`: `ResilienceFlowKit.priorityAgingWorkQueue(...)` — 기아 상태 방지 에이징 우선순위 작업 큐
- `skill-conc-delayed-wheel-timer-hashed`: `ResilienceFlowKit.hashedWheelTimer(...)` — O(1) 해시 타이밍 휠(Hashed Timing Wheel) 지연 타이머

## Batch 9 Expansion (Modules #41–#45)
- `skill-conc-idempotent-async-task-dedup`: `ResilienceFlowKit.idempotentAsyncDedup()` — 동일 키 비동기 작업 중복 실행 병합 및 `CompletableFuture` 공유기
- `skill-conc-health-aware-load-balancer`: `ResilienceFlowKit.healthAwareP2cBalancer(...)` — 실패율·인플라이트 부하 반영 P2C(Power of Two Choices) 로드밸런서
- `skill-conc-ewma-latency-load-balancer`: `ResilienceFlowKit.ewmaLatencyBalancer(...)` — EWMA 지수가중이동평균 응답시간 기반 로드밸런서
- `skill-conc-maglev-consistent-hasher`: `ResilienceFlowKit.maglevHasher(...)` — Google Maglev O(1) 룩업 테이블 일관성 해싱
- `skill-conc-graceful-drain-in-flight-gate`: `ResilienceFlowKit.gracefulDrainGate()` — 종료 시 신규 요청 차단 및 진행 중 작업 완료 대기 게이트

## Batch 10 Expansion (Modules #46–#50 — 50 Modules Complete)
- `skill-conc-async-saga-parallel-runner`: `ResilienceFlowKit.runParallelSaga(steps)` — 병렬 분기 실행 및 실패 시 역순 보상 비동기 Saga 러너
- `skill-conc-reactive-pull-stream-lite`: `ResilienceFlowKit.pullStreamOf(iterable)` — 배압(`request(n)`) 준수 지연 평가 Pull 스트림
- `skill-conc-thread-dump-deadlock-watcher`: `ResilienceFlowKit.deadlockWatcher()` — `ThreadMXBean` 데드락 감지 및 알림 콜백 워처
- `skill-conc-virtual-thread-pinning-guard`: `ResilienceFlowKit.virtualThreadLockGuard()` — `ReentrantLock` 기반 가상 스레드 피닝 방지 락 가드
- `skill-conc-chaos-latency-fault-injector`: `ResilienceFlowKit.chaosFaultInjector(...)` — 주입 가능 시드/지연 훅 카오스 장애 주입 인터셉터
