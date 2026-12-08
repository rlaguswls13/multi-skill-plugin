package com.msp.conc.fencinglock;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class FencingTokenLockManagerTest {

    @Test
    void tokensAreStrictlyMonotonicallyIncreasingAcrossAcquisitions() {
        FencingLockManager manager = new FencingLockManager();
        long prev = 0L;
        for (int i = 0; i < 10; i++) {
            try (FencingLease lease = manager.acquire("order-42")) {
                assertTrue(lease.token() > prev);
                prev = lease.token();
            }
        }
        assertEquals(10L, manager.currentTokenCounter());
    }

    @Test
    void mutualExclusionBlocksSecondHolderUntilReleased() {
        FencingLockManager manager = new FencingLockManager();
        FencingLease first = manager.acquire("inventory-sku-1");
        assertTrue(manager.isLocked("inventory-sku-1"));
        assertTrue(first.isActive());

        Optional<FencingLease> second = manager.tryAcquire("inventory-sku-1");
        assertTrue(second.isEmpty());
        assertThrows(IllegalStateException.class, () -> manager.acquire("inventory-sku-1"));

        assertTrue(first.release());
        assertFalse(first.isActive());
        assertFalse(manager.isLocked("inventory-sku-1"));

        try (FencingLease third = manager.acquire("inventory-sku-1")) {
            assertTrue(third.token() > first.token());
        }
    }

    @Test
    void gcPauseExpirationPreventsStaleUnlockAndStaleResourceWrite() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        FencingLockManager manager = new FencingLockManager(clock);
        FencingTokenGuard guard = new FencingTokenGuard();

        // Client 1 acquires lease with 5s TTL, then experiences a 10s GC pause
        FencingLease staleLease = manager.acquire("ledger-row-9", Duration.ofSeconds(5));
        clock.advance(Duration.ofSeconds(10));

        // Client 2 acquires new lease with higher fencing token and writes to storage
        FencingLease freshLease = manager.acquire("ledger-row-9", Duration.ofSeconds(5));
        assertTrue(freshLease.token() > staleLease.token());
        assertTrue(guard.validateAndAdvance("ledger-row-9", freshLease.token()));

        // Client 1 wakes up: stale write is rejected by guard, stale release does NOT unlock Client 2
        assertFalse(guard.validateAndAdvance("ledger-row-9", staleLease.token()));
        assertFalse(staleLease.release());
        assertTrue(freshLease.isActive());
        assertTrue(manager.isLocked("ledger-row-9"));
        assertEquals(freshLease.token(), guard.highestSeenToken("ledger-row-9"));
    }

    @Test
    void guardRejectsDuplicateAndOlderTokensAndThrowsOnRequire() {
        FencingTokenGuard guard = new FencingTokenGuard();

        assertTrue(guard.validateAndAdvance("acct-1", 5L));
        assertFalse(guard.validateAndAdvance("acct-1", 5L));
        assertFalse(guard.validateAndAdvance("acct-1", 3L));
        assertTrue(guard.validateAndAdvance("acct-1", 9L));

        StaleFencingTokenException ex = assertThrows(StaleFencingTokenException.class,
                () -> guard.requireValidAndAdvance("acct-1", 7L));
        assertEquals("acct-1", ex.key());
        assertEquals(7L, ex.presentedToken());
        assertEquals(9L, ex.highestSeenToken());
    }

    @Test
    void independentKeysDoNotInterfere() {
        FencingLockManager manager = new FencingLockManager();
        FencingTokenGuard guard = new FencingTokenGuard();

        try (FencingLease leaseA = manager.acquire("key-A");
             FencingLease leaseB = manager.acquire("key-B")) {
            assertNotEquals(leaseA.token(), leaseB.token());
            assertTrue(guard.validateAndAdvance("key-A", leaseA.token()));
            assertTrue(guard.validateAndAdvance("key-B", leaseB.token()));
        }
    }

    @Test
    void concurrentContentionPreservesMonotonicityAndExclusivity() throws Exception {
        FencingLockManager manager = new FencingLockManager();
        FencingTokenGuard guard = new FencingTokenGuard();
        List<Long> observedTokens = new CopyOnWriteArrayList<>();

        int threads = 8;
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futures.add(pool.submit(() -> {
                    int acquired = 0;
                    while (acquired < 25) {
                        Optional<FencingLease> opt = manager.tryAcquire("hot-key");
                        if (opt.isPresent()) {
                            try (FencingLease lease = opt.get()) {
                                assertTrue(guard.validateAndAdvance("hot-key", lease.token()));
                                observedTokens.add(lease.token());
                                acquired++;
                            }
                        } else {
                            Thread.yield();
                        }
                    }
                }));
            }
            for (Future<?> f : futures) {
                f.get();
            }
        }

        assertEquals(200, observedTokens.size());
        assertEquals(200L, guard.highestSeenToken("hot-key"));
        assertFalse(manager.isLocked("hot-key"));
    }

    @Test
    void invalidInputsThrowIllegalArgumentException() {
        FencingLockManager manager = new FencingLockManager();
        FencingTokenGuard guard = new FencingTokenGuard();

        assertThrows(IllegalArgumentException.class, () -> manager.acquire(" "));
        assertThrows(IllegalArgumentException.class, () -> manager.tryAcquire("k", Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> manager.tryAcquire("k", Duration.ofSeconds(-1)));
        assertThrows(IllegalArgumentException.class, () -> guard.validateAndAdvance("", 1L));
        assertThrows(IllegalArgumentException.class, () -> guard.validateAndAdvance("k", 0L));
        assertThrows(IllegalArgumentException.class, () -> guard.validateAndAdvance("k", -5L));
    }

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;

        private MutableClock(Instant initial) {
            this.current = new AtomicReference<>(initial);
        }

        void advance(Duration delta) {
            current.updateAndGet(t -> t.plus(delta));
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
            return current.get();
        }
    }
}
