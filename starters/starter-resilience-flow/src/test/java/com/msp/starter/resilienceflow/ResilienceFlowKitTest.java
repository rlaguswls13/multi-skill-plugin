package com.msp.starter.resilienceflow;

import com.msp.conc.aimd.AimdConcurrencyLimiter;
import com.msp.conc.aimd.AimdConfig;
import com.msp.conc.codel.CodelConfig;
import com.msp.conc.codel.CodelQueueDropper;
import com.msp.conc.decorrelatedjitter.DecorrelatedJitterBackoff;
import com.msp.conc.decorrelatedjitter.JitterStrategy;
import com.msp.conc.drr.DeficitRoundRobinScheduler;
import com.msp.conc.drr.DrrTask;
import com.msp.conc.fencinglock.FencingLease;
import com.msp.conc.fencinglock.FencingLockManager;
import com.msp.conc.fencinglock.FencingTokenGuard;
import com.msp.conc.gradient2.Gradient2ConcurrencyLimiter;
import com.msp.conc.gradient2.Gradient2Config;
import com.msp.conc.hrwhash.RendezvousHasher;
import com.msp.conc.hrwhash.WeightedNode;
import com.msp.conc.jumphash.KeyHashFunction;
import com.msp.conc.littlelaw.CapacityEstimate;
import com.msp.conc.littlelaw.LittleLawCapacityEstimator;
import com.msp.conc.wfq.WeightedFairQueueScheduler;
import com.msp.conc.wfq.WfqEntry;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
}
