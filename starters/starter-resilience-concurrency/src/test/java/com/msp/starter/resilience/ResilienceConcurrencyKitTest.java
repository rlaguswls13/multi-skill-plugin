package com.msp.starter.resilience;

import com.msp.cache.MemoryCache;
import com.msp.locker.KeyedLocker;
import com.msp.ratelimit.RateLimiter;
import com.msp.resilience.CircuitBreaker;
import com.msp.resilience.RetryExecutor;
import com.msp.singleflight.SingleFlight;
import com.msp.vthread.VirtualThreadRunner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ResilienceConcurrencyKitTest {

    @Test
    @DisplayName("Integrated resilience kit facade test")
    void testResilienceKit() throws Exception {
        RateLimiter limiter = ResilienceConcurrencyKit.createTokenBucketLimiter(5, Duration.ofSeconds(1));
        assertTrue(limiter.tryAcquire());

        RetryExecutor retry = ResilienceConcurrencyKit.createRetryExecutor(2, Duration.ofMillis(10));
        String val = retry.execute(() -> "success");
        assertEquals("success", val);

        CircuitBreaker cb = ResilienceConcurrencyKit.createCircuitBreaker("test-cb");
        assertEquals("cb-ok", cb.execute(() -> "cb-ok"));

        KeyedLocker<String> locker = ResilienceConcurrencyKit.createKeyedLocker();
        String lockedResult = locker.withLock("user:101", () -> "locked");
        assertEquals("locked", lockedResult);

        MemoryCache<String, String> cache = ResilienceConcurrencyKit.createLruCache(10, Duration.ofMinutes(1));
        cache.put("k1", "v1");
        assertEquals("v1", cache.get("k1").orElse(null));

        SingleFlight<String, String> sf = ResilienceConcurrencyKit.createSingleFlight();
        AtomicInteger count = new AtomicInteger();
        String res = sf.execute("key", () -> {
            count.incrementAndGet();
            return "data";
        });
        assertEquals("data", res);
        assertEquals(1, count.get());

        try (VirtualThreadRunner runner = ResilienceConcurrencyKit.createVirtualThreadRunner(4)) {
            var future = runner.submit(() -> "vthread-ok");
            assertEquals("vthread-ok", future.get());
        }
    }

    @Test
    @DisplayName("Enforce permit limits on both token bucket and sliding window rate limiters")
    void testRateLimitersExhaustPermits() {
        RateLimiter tokenBucket = ResilienceConcurrencyKit.createTokenBucketLimiter(2, Duration.ofSeconds(10));
        assertTrue(tokenBucket.tryAcquire());
        assertTrue(tokenBucket.tryAcquire());
        assertFalse(tokenBucket.tryAcquire());

        RateLimiter slidingWindow = ResilienceConcurrencyKit.createSlidingWindowLimiter(2, Duration.ofSeconds(10));
        assertTrue(slidingWindow.tryAcquire());
        assertTrue(slidingWindow.tryAcquire());
        assertFalse(slidingWindow.tryAcquire());
    }

    @Test
    @DisplayName("Retry transient failures until success and throw when max attempts are exhausted")
    void testRetryExecutorRecoveryAndExhaustion() throws Exception {
        RetryExecutor retry = ResilienceConcurrencyKit.createRetryExecutor(3, Duration.ofMillis(5));

        AtomicInteger attempts = new AtomicInteger();
        String recovered = retry.execute(() -> {
            if (attempts.incrementAndGet() < 3) {
                throw new IllegalStateException("transient");
            }
            return "recovered";
        });
        assertEquals("recovered", recovered);
        assertEquals(3, attempts.get());

        AtomicInteger failingAttempts = new AtomicInteger();
        assertThrows(RuntimeException.class, () -> retry.execute(() -> {
            failingAttempts.incrementAndGet();
            throw new IllegalStateException("permanent");
        }));
        assertEquals(3, failingAttempts.get());
    }

    @Test
    @DisplayName("Serialize concurrent updates per key with KeyedLocker and propagate CircuitBreaker errors")
    void testKeyedLockerAndCircuitBreaker() throws Exception {
        KeyedLocker<String> locker = ResilienceConcurrencyKit.createKeyedLocker();
        int[] counter = {0};
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> futures = new java.util.ArrayList<>();
            for (int i = 0; i < 20; i++) {
                futures.add(pool.submit(() -> locker.withLock("account:1", () -> {
                    int current = counter[0];
                    counter[0] = current + 1;
                    return counter[0];
                })));
            }
            for (Future<?> f : futures) {
                f.get();
            }
        }
        assertEquals(20, counter[0]);

        CircuitBreaker cb = ResilienceConcurrencyKit.createCircuitBreaker("payment-cb");
        assertThrows(IllegalArgumentException.class, () -> cb.execute(() -> {
            throw new IllegalArgumentException("bad-request");
        }));
    }

    @Test
    @DisplayName("Evict least recently used entry when LRU cache exceeds max capacity")
    void testLruCacheEvictionAndUpdate() {
        MemoryCache<String, String> cache = ResilienceConcurrencyKit.createLruCache(2, Duration.ofMinutes(5));
        cache.put("a", "1");
        cache.put("b", "2");
        // Access 'a' so 'b' becomes least recently used
        assertEquals("1", cache.get("a").orElseThrow());

        cache.put("c", "3");
        assertTrue(cache.get("a").isPresent());
        assertTrue(cache.get("c").isPresent());
        assertTrue(cache.get("b").isEmpty());

        cache.put("a", "updated");
        assertEquals("updated", cache.get("a").orElseThrow());
    }

    @Test
    @DisplayName("Deduplicate concurrent SingleFlight requests and execute batch tasks on VirtualThreadRunner")
    void testSingleFlightDeduplicationAndVirtualThreadRunner() throws Exception {
        SingleFlight<String, String> sf = ResilienceConcurrencyKit.createSingleFlight();
        AtomicInteger executions = new AtomicInteger();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);

        try (VirtualThreadRunner runner = ResilienceConcurrencyKit.createVirtualThreadRunner(4)) {
            CountDownLatch followersReady = new CountDownLatch(2);
            Callable<String> leaderTask = () -> sf.execute("hot-key", () -> {
                executions.incrementAndGet();
                entered.countDown();
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return "shared-value";
            });
            Callable<String> followerTask = () -> {
                followersReady.countDown();
                return sf.execute("hot-key", () -> {
                    executions.incrementAndGet();
                    return "shared-value";
                });
            };

            Future<String> f1 = runner.submit(leaderTask);
            entered.await();
            Future<String> f2 = runner.submit(followerTask);
            Future<String> f3 = runner.submit(followerTask);
            followersReady.await();
            Thread.sleep(50);
            release.countDown();

            assertEquals("shared-value", f1.get());
            assertEquals("shared-value", f2.get());
            assertEquals("shared-value", f3.get());
            assertEquals(1, executions.get());
        }
    }
}
