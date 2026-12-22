package com.msp.conc.keyedmutex;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Fine-grained per-key reentrant mutex pool (e.g., per {@code userId} or {@code orderId}) with
 * reference-counted automatic eviction so idle keys never leak memory.
 */
public final class KeyedReentrantMutexPool<K> {

    private static final class RefLock {
        final ReentrantLock lock = new ReentrantLock();
        final AtomicInteger refCount = new AtomicInteger(0);
    }

    public final class LockHandle implements AutoCloseable {
        private final K key;
        private final RefLock refLock;
        private boolean released;

        private LockHandle(K key, RefLock refLock) {
            this.key = key;
            this.refLock = refLock;
        }

        @Override
        public void close() {
            if (!released) {
                released = true;
                refLock.lock.unlock();
                if (refLock.refCount.decrementAndGet() == 0) {
                    locks.computeIfPresent(key, (k, existing) ->
                            (existing == refLock && existing.refCount.get() == 0) ? null : existing);
                }
            }
        }
    }

    private final ConcurrentHashMap<K, RefLock> locks = new ConcurrentHashMap<>();

    public LockHandle acquire(K key) {
        Objects.requireNonNull(key, "key cannot be null");
        RefLock refLock = locks.compute(key, (k, existing) -> {
            RefLock target = existing != null ? existing : new RefLock();
            target.refCount.incrementAndGet();
            return target;
        });
        refLock.lock.lock();
        return new LockHandle(key, refLock);
    }

    public <T> T withLock(K key, Supplier<T> action) {
        Objects.requireNonNull(action, "action cannot be null");
        try (LockHandle ignored = acquire(key)) {
            return action.get();
        }
    }

    public int activeKeyCount() {
        return locks.size();
    }
}
