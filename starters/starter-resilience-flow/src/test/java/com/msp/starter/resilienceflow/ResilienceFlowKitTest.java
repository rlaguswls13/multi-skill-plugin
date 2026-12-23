package com.msp.starter.resilienceflow;

import com.msp.conc.aimd.AimdConcurrencyLimiter;
import com.msp.conc.aimd.AimdConfig;
import com.msp.conc.channel.BoundedChannel;
import com.msp.conc.channel.OverflowPolicy;
import com.msp.conc.codel.CodelConfig;
import com.msp.conc.codel.CodelQueueDropper;
import com.msp.conc.creditbucket.BurstCreditConfig;
import com.msp.conc.creditbucket.CreditAcquireResult;
import com.msp.conc.creditbucket.QuotaBurstCreditBucket;
import com.msp.conc.decorrelatedjitter.DecorrelatedJitterBackoff;
import com.msp.conc.decorrelatedjitter.JitterStrategy;
import com.msp.conc.disruptorv2.ConsumerSequenceBarrier;
import com.msp.conc.disruptorv2.MultiProducerRingSequencer;
import com.msp.conc.disruptorv2.Sequence;
import com.msp.conc.disruptorv2.WaitStrategy;
import com.msp.conc.drr.DeficitRoundRobinScheduler;
import com.msp.conc.drr.DrrTask;
import com.msp.conc.fencinglock.FencingLease;
import com.msp.conc.fencinglock.FencingLockManager;
import com.msp.conc.fencinglock.FencingTokenGuard;
import com.msp.conc.gradient2.Gradient2ConcurrencyLimiter;
import com.msp.conc.gradient2.Gradient2Config;
import com.msp.conc.hrwhash.RendezvousHasher;
import com.msp.conc.hrwhash.WeightedNode;
import com.msp.conc.htb.HierarchicalTokenBucket;
import com.msp.conc.htb.HtbAcquireResult;
import com.msp.conc.htb.HtbNodeConfig;
import com.msp.conc.jumphash.KeyHashFunction;
import com.msp.conc.littlelaw.CapacityEstimate;
import com.msp.conc.littlelaw.LittleLawCapacityEstimator;
import com.msp.conc.vactor.ActorMailbox;
import com.msp.conc.vactor.VirtualActorSystem;
import com.msp.conc.wfq.WeightedFairQueueScheduler;
import com.msp.conc.wfq.WfqEntry;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class ResilienceFlowKitTest {

    @Test
    void aimdLimiterAdaptsLimitViaFacade() {
        AtomicLong clock = new AtomicLong(0L);
        AimdConfig config = AimdConfig.of(2, 10, 4, 0.5, Duration.ofMillis(100));
        AimdConcurrencyLimiter limiter = ResilienceFlowKit.aimdLimiter(config, clock::get);

        try (AimdConcurrencyLimiter.Permit p = limiter.tryAcquire().orElseThrow()) {
            clock.addAndGet(Duration.ofMillis(10).toNanos());
            p.onSuccess();
        }
        assertEquals(5, limiter.currentLimit());

        try (AimdConcurrencyLimiter.Permit p = limiter.tryAcquire().orElseThrow()) {
            p.onDrop();
        }
        assertEquals(2, limiter.currentLimit());
    }

    @Test
    void decorrelatedAndFullJitterBackoffWorkDeterministicallyViaFacade() {
        DecorrelatedJitterBackoff dec = ResilienceFlowKit.decorrelatedJitter(100L, 4_000L, 2026L);
        List<Long> schedule = dec.previewScheduleMillis(8);
        assertEquals(8, schedule.size());
        assertTrue(schedule.stream().allMatch(d -> d >= 100L && d <= 4_000L));

        DecorrelatedJitterBackoff equal = ResilienceFlowKit.jitterBackoff(100L, 2_000L, JitterStrategy.EQUAL, 2026L);
        long attempt3 = equal.delayForAttemptMillis(3); // expCap = 800, equal in [400, 800]
        assertTrue(attempt3 >= 400L && attempt3 <= 800L);
    }

    @Test
    void fencingLockAndStaleGuardProtectCriticalResourceViaFacade() {
        FencingLockManager lockManager = ResilienceFlowKit.fencingLockManager();
        FencingTokenGuard guard = ResilienceFlowKit.fencingTokenGuard();

        long firstToken;
        try (FencingLease lease1 = lockManager.acquire("account-100")) {
            firstToken = lease1.token();
            assertTrue(guard.validateAndAdvance("account-100", firstToken));
        }

        try (FencingLease lease2 = lockManager.acquire("account-100")) {
            assertTrue(lease2.token() > firstToken);
            assertTrue(guard.validateAndAdvance("account-100", lease2.token()));
            assertFalse(guard.validateAndAdvance("account-100", firstToken));
        }
    }

    @Test
    void jumpConsistentHashRoutesKeysDeterministicallyViaFacade() {
        int bucketSha = ResilienceFlowKit.jumpHash("tenant-alpha:user-9", 16);
        int bucketFnv = ResilienceFlowKit.jumpHash("tenant-alpha:user-9", 16, KeyHashFunction.FNV1A_64);
        int bucketLong = ResilienceFlowKit.jumpHash(987654321L, 16);

        assertTrue(bucketSha >= 0 && bucketSha < 16);
        assertTrue(bucketFnv >= 0 && bucketFnv < 16);
        assertTrue(bucketLong >= 0 && bucketLong < 16);

        List<String> shards = List.of("db-0", "db-1", "db-2", "db-3");
        String shard = ResilienceFlowKit.selectJumpBucket("tenant-alpha:user-9", shards);
        assertEquals(shard, ResilienceFlowKit.selectJumpBucket("tenant-alpha:user-9", shards));
    }

    @Test
    void rendezvousHrwSelectsPrimaryAndWeightedReplicasViaFacade() {
        List<WeightedNode> nodes = List.of(
                WeightedNode.of("edge-seoul", 2.0),
                WeightedNode.of("edge-tokyo", 1.5),
                WeightedNode.of("edge-singapore", 1.0)
        );
        RendezvousHasher hasher = ResilienceFlowKit.weightedRendezvousHasher(nodes);

        String primary = ResilienceFlowKit.selectRendezvousNode("video-chunk-44", nodes).orElseThrow();
        List<String> replicas = ResilienceFlowKit.selectRendezvousReplicas("video-chunk-44", nodes, 2);

        assertEquals(2, replicas.size());
        assertEquals(primary, replicas.get(0));
        assertEquals(primary, hasher.selectNode("video-chunk-44").orElseThrow());
    }

    @Test
    void endToEndMicroserviceResiliencePipelineCombinesAllFiveSkills() {
        // 1. Route order to shard (Jump Hash) and replica nodes (Rendezvous HRW)
        String orderKey = "order:2026:99001";
        int shard = ResilienceFlowKit.jumpHash(orderKey, 8);
        RendezvousHasher cluster = ResilienceFlowKit.rendezvousHasher(List.of("node-a", "node-b", "node-c"));
        List<String> targets = cluster.selectTopN(orderKey, 2);
        assertEquals(2, targets.size());

        // 2. Guard downstream call with AIMD concurrency limiter + Fencing Lock + Retry Backoff
        AimdConcurrencyLimiter limiter = ResilienceFlowKit.aimdLimiter(1, 16, 4, 0.5, Duration.ofMillis(200));
        FencingLockManager lockManager = ResilienceFlowKit.fencingLockManager();
        FencingTokenGuard guard = ResilienceFlowKit.fencingTokenGuard();
        DecorrelatedJitterBackoff.BackoffSession retry = ResilienceFlowKit.decorrelatedJitter(50L, 1_000L, 7L).newSession();

        String lockKey = "shard-" + shard + ":" + orderKey;
        try (AimdConcurrencyLimiter.Permit permit = limiter.tryAcquire().orElseThrow();
             FencingLease lease = lockManager.acquire(lockKey)) {
            assertTrue(guard.validateAndAdvance(lockKey, lease.token()));
            long simulatedRetryDelay = retry.nextDelayMillis();
            assertTrue(simulatedRetryDelay >= 50L && simulatedRetryDelay <= 150L);
            permit.onSuccess();
        }

        assertEquals(0, limiter.inFlight());
        assertEquals(5, limiter.currentLimit());
        assertFalse(lockManager.isLocked(lockKey));
    }

    @Test
    void gradient2LimiterAdaptsToShortVsLongRttViaFacade() {
        AtomicLong clock = new AtomicLong(0L);
        Gradient2Config config = Gradient2Config.builder()
                .minLimit(2)
                .maxLimit(50)
                .initialLimit(20)
                .shortAlpha(0.8)
                .longAlpha(0.05)
                .smoothing(0.5)
                .queueSize(4)
                .build();
        Gradient2ConcurrencyLimiter limiter = ResilienceFlowKit.gradient2Limiter(config, clock::get);

        for (int i = 0; i < 6; i++) {
            try (Gradient2ConcurrencyLimiter.Permit p = limiter.tryAcquire().orElseThrow()) {
                clock.addAndGet(Duration.ofMillis(10).toNanos());
                p.onSuccess();
            }
        }
        int steadyLimit = limiter.currentLimit();
        assertTrue(steadyLimit > 20);

        for (int i = 0; i < 4; i++) {
            try (Gradient2ConcurrencyLimiter.Permit p = limiter.tryAcquire().orElseThrow()) {
                clock.addAndGet(Duration.ofMillis(120).toNanos());
                p.onSuccess();
            }
        }
        assertTrue(limiter.currentLimit() < steadyLimit);
        assertTrue(limiter.lastGradient() >= 0.5 && limiter.lastGradient() < 1.0);
    }

    @Test
    void codelQueueDropperDropsStaleQueuedItemsViaFacade() {
        AtomicLong clock = new AtomicLong(0L);
        CodelQueueDropper<String> dropper = ResilienceFlowKit.codelQueueDropper(
                CodelConfig.of(Duration.ofMillis(10), Duration.ofMillis(50), 16),
                clock::get
        );

        dropper.enqueue("req-1");
        dropper.enqueue("req-2");
        dropper.enqueue("req-3");

        clock.set(Duration.ofMillis(20).toNanos());
        assertEquals(Optional.of("req-1"), dropper.dequeue());

        clock.set(Duration.ofMillis(80).toNanos());
        assertEquals(Optional.of("req-3"), dropper.dequeue());
        assertTrue(dropper.isDropping());
        assertEquals(1L, dropper.snapshot().totalSojournDropped());
    }

    @Test
    void littleLawCapacityEstimatorComputesStaticAndRealTimeSizingViaFacade() {
        assertEquals(15.0, ResilienceFlowKit.estimateConcurrency(300.0, Duration.ofMillis(50)), 1e-9);
        CapacityEstimate staticEst = ResilienceFlowKit.estimateCapacity(100.0, Duration.ofMillis(100), 1.25);
        assertEquals(13, staticEst.recommendedConcurrency());
        assertEquals(16, staticEst.recommendedThreadPoolSize());

        AtomicLong clock = new AtomicLong(0L);
        LittleLawCapacityEstimator rt = ResilienceFlowKit.littleLawEstimator(
                Duration.ofSeconds(4), 1.0, 1.5, 0.75, Duration.ofSeconds(1), clock::get);
        for (int i = 0; i < 40; i++) {
            rt.recordRequest(Duration.ofMillis(100));
            clock.addAndGet(Duration.ofMillis(50).toNanos());
        }
        CapacityEstimate live = rt.currentEstimate();
        assertEquals(10.0, live.arrivalRatePerSecond(), 1e-9);
        assertEquals(1.0, live.meanConcurrency(), 1e-9);
        assertEquals(2, live.recommendedConcurrency());
    }

    @Test
    void weightedFairQueueSchedulerEnforcesProportionalFairnessViaFacade() {
        WeightedFairQueueScheduler<String> wfq = ResilienceFlowKit.weightedFairQueueScheduler();
        wfq.registerFlow("enterprise", 3.0);
        wfq.registerFlow("free", 1.0);

        for (int i = 0; i < 20; i++) {
            wfq.enqueue("enterprise", "e-" + i);
            wfq.enqueue("free", "f-" + i);
        }

        Map<String, Integer> dispatched = new HashMap<>();
        for (int i = 0; i < 16; i++) {
            WfqEntry<String> entry = wfq.pollEntry().orElseThrow();
            dispatched.merge(entry.flowId(), 1, Integer::sum);
        }
        assertEquals(12, dispatched.get("enterprise"));
        assertEquals(4, dispatched.get("free"));
    }

    @Test
    void deficitRoundRobinSchedulerBalancesVariableCostFlowsViaFacade() {
        DeficitRoundRobinScheduler<String> drr = ResilienceFlowKit.deficitRoundRobinScheduler();
        drr.registerFlow("small", 200);
        drr.registerFlow("large", 200);

        drr.enqueue("small", "s1", 50);
        drr.enqueue("small", "s2", 50);
        drr.enqueue("small", "s3", 100);
        drr.enqueue("large", "l1", 200);

        DrrTask<String> t1 = drr.pollTask().orElseThrow();
        DrrTask<String> t2 = drr.pollTask().orElseThrow();
        DrrTask<String> t3 = drr.pollTask().orElseThrow();
        DrrTask<String> t4 = drr.pollTask().orElseThrow();

        assertEquals("small", t1.flowId());
        assertEquals("small", t2.flowId());
        assertEquals("small", t3.flowId());
        assertEquals("large", t4.flowId());
        assertEquals(400L, drr.snapshot().totalCostDispatched());
    }

    @Test
    void endToEndBatch2TrafficShapingPipelineCombinesAllNewSkills() {
        // 1. Estimate initial concurrency & queue capacity via Little's Law
        CapacityEstimate sizing = ResilienceFlowKit.estimateCapacity(200.0, Duration.ofMillis(50), 1.2);
        assertEquals(12, sizing.recommendedConcurrency());

        // 2. Initialize Gradient2 limiter, CoDel dropper, WFQ, and DRR schedulers
        AtomicLong clock = new AtomicLong(0L);
        Gradient2ConcurrencyLimiter limiter = ResilienceFlowKit.gradient2Limiter(
                Gradient2Config.of(2, sizing.recommendedThreadPoolSize() * 2, sizing.recommendedConcurrency()),
                clock::get
        );
        CodelQueueDropper<String> codel = ResilienceFlowKit.codelQueueDropper(
                CodelConfig.of(Duration.ofMillis(10), Duration.ofMillis(100), sizing.recommendedQueueCapacity()),
                clock::get
        );
        WeightedFairQueueScheduler<String> wfq = ResilienceFlowKit.weightedFairQueueScheduler();
        wfq.registerFlow("vip", 2.0);
        wfq.registerFlow("std", 1.0);
        wfq.enqueue("vip", "job-vip-1");
        wfq.enqueue("std", "job-std-1");

        DeficitRoundRobinScheduler<String> drr = ResilienceFlowKit.deficitRoundRobinScheduler();
        drr.registerFlow("vip", 100);
        drr.enqueue("vip", wfq.poll().orElseThrow(), 80);

        String scheduled = drr.poll().orElseThrow();
        assertTrue(codel.enqueue(scheduled));
        clock.addAndGet(Duration.ofMillis(3).toNanos());

        String dequeued = codel.dequeue().orElseThrow();
        assertEquals("job-vip-1", dequeued);

        try (Gradient2ConcurrencyLimiter.Permit permit = limiter.tryAcquire().orElseThrow()) {
            clock.addAndGet(Duration.ofMillis(12).toNanos());
            permit.onSuccess();
        }
        assertEquals(0, limiter.inFlight());
        assertFalse(codel.isDropping());
    }

    @Test
    void hierarchicalTokenBucketBorrowsParentCapacityViaFacade() {
        AtomicLong clock = new AtomicLong(0L);
        HierarchicalTokenBucket htb = ResilienceFlowKit.hierarchicalTokenBucket(
                HtbNodeConfig.root("root", 100.0, 100.0), clock::get);
        htb.addChild("root", new HtbNodeConfig("tenant-a", 30.0, 70.0, 30.0, 70.0));

        assertEquals(HtbAcquireResult.ACCEPTED_GUARANTEED, htb.acquireWithDetail("tenant-a", 30.0));
        assertEquals(HtbAcquireResult.ACCEPTED_BORROWED, htb.acquireWithDetail("tenant-a", 40.0));
        assertEquals(HtbAcquireResult.REJECTED_CEILING, htb.acquireWithDetail("tenant-a", 1.0));
    }

    @Test
    void burstCreditBucketAccruesAndSpendsCreditsViaFacade() {
        AtomicLong clock = new AtomicLong(0L);
        QuotaBurstCreditBucket bucket = ResilienceFlowKit.burstCreditBucket(
                BurstCreditConfig.of(10.0, 40.0, 50.0, 0.0), clock::get);

        clock.addAndGet(Duration.ofSeconds(2).toNanos());
        assertEquals(20.0, bucket.currentCreditBalance(), 1e-6);

        assertEquals(CreditAcquireResult.ACCEPTED_BASELINE, bucket.acquireWithDetail(10.0));
        assertEquals(CreditAcquireResult.ACCEPTED_BURST_CREDIT, bucket.acquireWithDetail(15.0));
        assertEquals(5.0, bucket.currentCreditBalance(), 1e-6);
    }

    @Test
    void boundedChannelSupportsBackpressureAndCloseDrainingViaFacade() throws InterruptedException {
        BoundedChannel<String> channel = ResilienceFlowKit.boundedChannel(2, OverflowPolicy.DROP_OLDEST);
        assertTrue(channel.send("a"));
        assertTrue(channel.send("b"));
        assertTrue(channel.send("c")); // drops "a"
        channel.close();

        assertEquals(Optional.of("b"), channel.receive());
        assertEquals(Optional.of("c"), channel.receive());
        assertEquals(Optional.empty(), channel.receive());
    }

    @Test
    void ringSequencerPublishesAndConsumesLockFreeViaFacade() throws InterruptedException {
        MultiProducerRingSequencer<String> ring = ResilienceFlowKit.ringSequencer(8, WaitStrategy.YIELDING);
        Sequence consumer = ring.newConsumerSequence();
        ConsumerSequenceBarrier barrier = ring.newBarrier();

        long seq = ring.publishEvent("evt-0");
        assertEquals(0L, seq);
        long available = barrier.waitFor(0L, Duration.ofSeconds(1));
        assertEquals(0L, available);
        assertEquals("evt-0", ring.get(0L));
        consumer.setRelease(0L);
        assertEquals(8L, ring.remainingCapacity());
    }

    @Test
    void virtualThreadActorMailboxAndBatch3EndToEndPipelineWorkViaFacade() throws Exception {
        AtomicLong clock = new AtomicLong(0L);
        HierarchicalTokenBucket htb = ResilienceFlowKit.hierarchicalTokenBucket(
                HtbNodeConfig.root("global", 50.0, 50.0), clock::get);
        htb.addChild("global", new HtbNodeConfig("tenant-vip", 20.0, 50.0, 20.0, 50.0));

        QuotaBurstCreditBucket credits = ResilienceFlowKit.burstCreditBucket(
                BurstCreditConfig.of(5.0, 20.0, 50.0, 10.0), clock::get);
        BoundedChannel<String> ingress = ResilienceFlowKit.boundedChannel(8);
        MultiProducerRingSequencer<String> ring = ResilienceFlowKit.ringSequencer(16);
        Sequence ringConsumer = ring.newConsumerSequence();
        ConsumerSequenceBarrier barrier = ring.newBarrier();

        try (VirtualActorSystem system = ResilienceFlowKit.virtualActorSystem()) {
            ActorMailbox<String> worker = system.spawn("order-actor", 16, payload -> "processed:" + payload);

            // Ingress -> HTB + Credit check -> BoundedChannel -> RingSequencer -> Virtual Thread Actor
            assertTrue(htb.tryAcquire("tenant-vip", 1.0));
            assertTrue(credits.tryAcquire(1.0));
            assertTrue(ingress.send("order-777"));
            ingress.close();

            String msg = ingress.receive().orElseThrow();
            ring.publishEvent(msg);
            long available = barrier.waitFor(0L, Duration.ofSeconds(1));
            assertEquals(0L, available);

            String result = worker.<String>ask(ring.get(0L), Duration.ofSeconds(2)).get(2, TimeUnit.SECONDS);
            ringConsumer.setRelease(0L);

            assertEquals("processed:order-777", result);
            assertTrue(system.shutdownAll(Duration.ofSeconds(2)));
        }
    }

    @Test
    void batch4ResilienceSkillsThroughFacade() throws Exception {
        var all = ResilienceFlowKit.invokeAllFailFast(List.of(() -> "x", () -> "y"), Duration.ofSeconds(2));
        assertEquals(List.of("x", "y"), all);

        var q = ResilienceFlowKit.runQuorum(List.of(() -> 1, () -> 2), 2, Duration.ofSeconds(2));
        assertTrue(q.quorumMet());

        var spec = ResilienceFlowKit.executeSpeculative(() -> "fast", () -> "bak",
                Duration.ofMillis(100), Duration.ofSeconds(1));
        assertEquals("fast", spec.value());

        var cb = ResilienceFlowKit.countCircuitBreaker(2, 2, 0.5, Duration.ofSeconds(5), 1, java.time.Clock.systemUTC());
        cb.recordFailure();
        cb.recordFailure();
        assertEquals(com.msp.conc.cbcount.CountWindowCircuitBreaker.State.OPEN, cb.state());

        var scb = ResilienceFlowKit.slowCallCircuitBreaker(2, 2, Duration.ofMillis(50), 0.5,
                Duration.ofSeconds(5), System::nanoTime);
        scb.recordDuration(Duration.ofMillis(60));
        scb.recordDuration(Duration.ofMillis(60));
        assertEquals(com.msp.conc.cbslow.SlowCallCircuitBreaker.State.OPEN, scb.state());
    }

    @Test
    void batch5ResilienceSkillsThroughFacade() throws Exception {
        var reg = ResilienceFlowKit.circuitBreakerRegistry(
                new com.msp.conc.cbregistry.CircuitBreakerRegistry.Config(2, 1, Duration.ofSeconds(5)),
                java.time.Clock.systemUTC());
        assertEquals("ok", reg.getOrCreate("orders").execute(() -> "ok"));

        var sb = ResilienceFlowKit.semaphoreBulkhead(2, Duration.ZERO);
        assertEquals(42, sb.execute(() -> 42));

        try (var tpb = ResilienceFlowKit.threadPoolBulkhead("t1", 1, 2)) {
            assertEquals("done", tpb.submit(() -> "done").get(2, TimeUnit.SECONDS));
        }

        var rb = ResilienceFlowKit.retryBudget(0.2, 2);
        assertTrue(rb.tryAcquireRetry());

        String val = ResilienceFlowKit.runWithDeadline(java.time.Instant.now().plusSeconds(10), () -> "in-time");
        assertEquals("in-time", val);
    }

    @Test
    void batch6ResilienceSkillsThroughFacade() throws Exception {
        var outcome = ResilienceFlowKit.<String>fallbackChain()
                .addStep("p", () -> { throw new RuntimeException("boom"); })
                .addStep("b", () -> "ok")
                .execute();
        assertEquals("ok", outcome.value());

        var loader = ResilienceFlowKit.<String, String>coalescingBatchLoader(4, keys -> Map.of("k1", "v1"));
        var f = loader.load("k1");
        loader.dispatch();
        assertEquals("v1", f.join());

        var db = ResilienceFlowKit.doubleBufferSwapper("A", "B");
        assertEquals("B", db.swap());

        var rcu = ResilienceFlowKit.rcuHolder(1);
        assertEquals(2, rcu.update(v -> v + 1).value());

        var stack = ResilienceFlowKit.<String>treiberStack();
        stack.push("top");
        assertEquals(Optional.of("top"), stack.pop());
    }

    @Test
    void batch7ResilienceSkillsThroughFacade() {
        var q = ResilienceFlowKit.<String>michaelScottQueue();
        q.enqueue("m1");
        assertEquals(Optional.of("m1"), q.dequeue());

        var eb = ResilienceFlowKit.epochReclaimer();
        int[] freed = {0};
        eb.retire(() -> freed[0]++);
        assertEquals(1, eb.advanceAndReclaim());

        var wd = ResilienceFlowKit.leaseRenewalWatchdog(java.time.Clock.systemUTC());
        wd.register("k1", Duration.ofSeconds(10), 0.5, () -> true);
        assertTrue(wd.isHeld("k1"));

        var pool = ResilienceFlowKit.<String>keyedMutexPool();
        assertEquals("ok", pool.withLock("u1", () -> "ok"));
        assertEquals(0, pool.activeKeyCount());

        var multi = ResilienceFlowKit.orderedMultiLockAcquirer();
        assertEquals("done", multi.withLocks(List.of("b", "a"), () -> "done"));
    }

    @Test
    void batch8ResilienceSkillsThroughFacade() throws Exception {
        var pipe = ResilienceFlowKit.<Integer>phaserStagePipeline().addStage(x -> x + 1).addStage(x -> x * 2);
        assertEquals(List.of(4, 6), pipe.executeAll(List.of(1, 2)));

        var dq = ResilienceFlowKit.<String>workStealingDeque(4);
        dq.pushBottom("a");
        dq.pushBottom("b");
        assertEquals(Optional.of("a"), dq.stealTop());
        assertEquals(Optional.of("b"), dq.popBottom());

        AtomicLong clk = new AtomicLong(0L);
        try (var rle = ResilienceFlowKit.rateLimitedExecutor(
                java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor(), 10, 1, clk::get)) {
            assertEquals("ok", rle.trySubmit(() -> "ok").get());
        }

        var aq = ResilienceFlowKit.<String>priorityAgingWorkQueue(java.time.Clock.systemUTC(), 1.0);
        aq.offer("x", 5.0);
        assertEquals(Optional.of("x"), aq.poll());

        var wheel = ResilienceFlowKit.hashedWheelTimer(10, 8);
        int[] fired = {0};
        wheel.schedule(20, () -> fired[0]++);
        assertEquals(1, wheel.advanceTicks(2));
        assertEquals(1, fired[0]);
    }

    @Test
    void batch9ResilienceSkillsThroughFacade() throws Exception {
        var dedup = ResilienceFlowKit.<String, String>idempotentAsyncDedup();
        assertEquals("ok", dedup.execute("k", () -> java.util.concurrent.CompletableFuture.completedFuture("ok")).join());

        var p2c = ResilienceFlowKit.healthAwareP2cBalancer(List.of("n1", "n2"), new java.util.Random(1));
        String chosen = p2c.selectAndAcquire();
        p2c.release(chosen, true);
        assertEquals(0, p2c.inFlightCount(chosen));

        var ewma = ResilienceFlowKit.ewmaLatencyBalancer(List.of("a", "b"), 0.5, 10.0);
        ewma.recordLatency("b", 2.0);
        assertEquals("b", ewma.selectFastest());

        var maglev = ResilienceFlowKit.maglevHasher(List.of("b1", "b2", "b3"), 101);
        assertNotNull(maglev.lookup("user-1"));

        var gate = ResilienceFlowKit.gracefulDrainGate();
        assertTrue(gate.beginDrainAndAwait(Duration.ofMillis(50)));
    }

    @Test
    void batch10ResilienceSkillsThroughFacade() {
        assertTrue(ResilienceFlowKit.runParallelSaga(List.of(
                new com.msp.conc.parallelsaga.AsyncParallelSagaRunner.SagaStep("s1", () -> "ok", () -> {}))).succeeded());
        assertEquals(List.of(2, 4), ResilienceFlowKit.pullStreamOf(List.of(1, 2, 3)).map(x -> x * 2).request(2));
        assertFalse(ResilienceFlowKit.deadlockWatcher().scanOnce().deadlockDetected());
        assertEquals("ok", ResilienceFlowKit.virtualThreadLockGuard().callLocked(() -> "ok"));
        assertEquals("ok", ResilienceFlowKit.chaosFaultInjector(0.0, 0.0, 10L, new java.util.Random(1), d -> {}).execute(() -> "ok"));
    }
}
