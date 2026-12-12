package com.msp.starter.resilienceflow;

import com.msp.conc.aimd.AimdConcurrencyLimiter;
import com.msp.conc.aimd.AimdConfig;
import com.msp.conc.codel.CodelConfig;
import com.msp.conc.codel.CodelQueueDropper;
import com.msp.conc.decorrelatedjitter.BackoffConfig;
import com.msp.conc.decorrelatedjitter.DecorrelatedJitterBackoff;
import com.msp.conc.decorrelatedjitter.JitterStrategy;
import com.msp.conc.drr.DeficitRoundRobinScheduler;
import com.msp.conc.fencinglock.FencingLockManager;
import com.msp.conc.fencinglock.FencingTokenGuard;
import com.msp.conc.gradient2.Gradient2ConcurrencyLimiter;
import com.msp.conc.gradient2.Gradient2Config;
import com.msp.conc.hrwhash.RendezvousHasher;
import com.msp.conc.hrwhash.WeightedNode;
import com.msp.conc.jumphash.JumpConsistentHasher;
import com.msp.conc.jumphash.KeyHashFunction;
import com.msp.conc.littlelaw.CapacityEstimate;
import com.msp.conc.littlelaw.LittleLawCapacityEstimator;
import com.msp.conc.wfq.WeightedFairQueueScheduler;

import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * Unified Facade Kit for {@code starter-resilience-flow} (Group G05: Concurrency, Distributed Lock,
 * Resilience &amp; Traffic Control — Wave 3).
 */
public final class ResilienceFlowKit {

    private ResilienceFlowKit() {
    }

    // --- 1. TCP AIMD Adaptive Concurrency Limiter ---

    public static AimdConcurrencyLimiter aimdLimiter(
            int minLimit,
            int maxLimit,
            int initialLimit,
            double backoffRatio,
            Duration rttThreshold
    ) {
        return new AimdConcurrencyLimiter(
                AimdConfig.of(minLimit, maxLimit, initialLimit, backoffRatio, rttThreshold));
    }

    public static AimdConcurrencyLimiter aimdLimiter(AimdConfig config) {
        return new AimdConcurrencyLimiter(config);
    }

    public static AimdConcurrencyLimiter aimdLimiter(AimdConfig config, LongSupplier nanoClock) {
        return new AimdConcurrencyLimiter(config, nanoClock);
    }

    // --- 2. AWS Decorrelated / Full / Equal Jitter Backoff ---

    public static DecorrelatedJitterBackoff decorrelatedJitter(long baseDelayMillis, long maxDelayMillis) {
        return new DecorrelatedJitterBackoff(BackoffConfig.decorrelated(baseDelayMillis, maxDelayMillis));
    }

    public static DecorrelatedJitterBackoff decorrelatedJitter(long baseDelayMillis, long maxDelayMillis, long seed) {
        return new DecorrelatedJitterBackoff(BackoffConfig.decorrelated(baseDelayMillis, maxDelayMillis), seed);
    }

    public static DecorrelatedJitterBackoff jitterBackoff(
            long baseDelayMillis,
            long maxDelayMillis,
            JitterStrategy strategy,
            long seed
    ) {
        return new DecorrelatedJitterBackoff(BackoffConfig.of(baseDelayMillis, maxDelayMillis, strategy), seed);
    }

    // --- 3. Fencing Token Lock Manager & Resource-Side Stale Guard ---

    public static FencingLockManager fencingLockManager() {
        return new FencingLockManager();
    }

    public static FencingLockManager fencingLockManager(Clock clock) {
        return new FencingLockManager(clock);
    }

    public static FencingTokenGuard fencingTokenGuard() {
        return new FencingTokenGuard();
    }

    // --- 4. Google Jump Consistent Hasher ---

    public static int jumpHash(long key, int numBuckets) {
        return JumpConsistentHasher.jumpConsistentHash(key, numBuckets);
    }

    public static int jumpHash(String key, int numBuckets) {
        return JumpConsistentHasher.hash(key, numBuckets);
    }

    public static int jumpHash(String key, int numBuckets, KeyHashFunction hashFunction) {
        return JumpConsistentHasher.hash(key, numBuckets, hashFunction);
    }

    public static <T> T selectJumpBucket(String key, List<T> buckets) {
        return JumpConsistentHasher.selectBucket(key, buckets);
    }

    // --- 5. Rendezvous (HRW) Distributed Node Selector ---

    public static RendezvousHasher rendezvousHasher(Collection<String> nodeIds) {
        return RendezvousHasher.withNodeIds(nodeIds);
    }

    public static RendezvousHasher weightedRendezvousHasher(Collection<WeightedNode> nodes) {
        return new RendezvousHasher(nodes);
    }

    public static Optional<String> selectRendezvousNode(String key, Collection<WeightedNode> nodes) {
        return RendezvousHasher.select(key, nodes);
    }

    public static List<String> selectRendezvousReplicas(String key, Collection<WeightedNode> nodes, int replicas) {
        return RendezvousHasher.selectTopN(key, nodes, replicas);
    }

    // --- 6. Netflix Gradient2 Adaptive Concurrency Limiter ---

    public static Gradient2ConcurrencyLimiter gradient2Limiter(int minLimit, int maxLimit, int initialLimit) {
        return new Gradient2ConcurrencyLimiter(Gradient2Config.of(minLimit, maxLimit, initialLimit));
    }

    public static Gradient2ConcurrencyLimiter gradient2Limiter(Gradient2Config config) {
        return new Gradient2ConcurrencyLimiter(config);
    }

    public static Gradient2ConcurrencyLimiter gradient2Limiter(Gradient2Config config, LongSupplier nanoClock) {
        return new Gradient2ConcurrencyLimiter(config, nanoClock);
    }

    // --- 7. CoDel (Controlled Delay) AQM Queue Dropper ---

    public static <T> CodelQueueDropper<T> codelQueueDropper(
            Duration targetDelay,
            Duration interval,
            int maxQueueCapacity
    ) {
        return new CodelQueueDropper<>(CodelConfig.of(targetDelay, interval, maxQueueCapacity));
    }

    public static <T> CodelQueueDropper<T> codelQueueDropper(CodelConfig config, LongSupplier nanoClock) {
        return new CodelQueueDropper<>(config, nanoClock);
    }

    // --- 8. Little's Law Capacity & Thread-Pool Estimator ---

    public static double estimateConcurrency(double arrivalRatePerSecond, Duration averageLatency) {
        return LittleLawCapacityEstimator.estimateConcurrency(arrivalRatePerSecond, averageLatency);
    }

    public static CapacityEstimate estimateCapacity(
            double arrivalRatePerSecond,
            Duration averageLatency,
            double headroomFactor
    ) {
        return LittleLawCapacityEstimator.estimateCapacity(arrivalRatePerSecond, averageLatency, headroomFactor);
    }

    public static LittleLawCapacityEstimator littleLawEstimator(
            Duration observationWindow,
            double headroomFactor,
            double targetUtilization,
            Duration burstWindow
    ) {
        return new LittleLawCapacityEstimator(observationWindow, headroomFactor, targetUtilization, burstWindow);
    }

    public static LittleLawCapacityEstimator littleLawEstimator(
            Duration observationWindow,
            double latencyAlpha,
            double headroomFactor,
            double targetUtilization,
            Duration burstWindow,
            LongSupplier nanoClock
    ) {
        return new LittleLawCapacityEstimator(
                observationWindow,
                latencyAlpha,
                headroomFactor,
                targetUtilization,
                burstWindow,
                nanoClock
        );
    }

    // --- 9. Multi-Tenant Weighted Fair Queueing (WFQ) Scheduler ---

    public static <T> WeightedFairQueueScheduler<T> weightedFairQueueScheduler() {
        return new WeightedFairQueueScheduler<>();
    }

    // --- 10. Deficit Round-Robin (DRR) Variable-Cost Scheduler ---

    public static <T> DeficitRoundRobinScheduler<T> deficitRoundRobinScheduler() {
        return new DeficitRoundRobinScheduler<>();
    }
}
