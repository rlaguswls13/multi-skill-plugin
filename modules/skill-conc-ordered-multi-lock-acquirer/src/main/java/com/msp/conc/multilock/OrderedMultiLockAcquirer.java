package com.msp.conc.multilock;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Deadlock-free multi-resource lock acquirer that deduplicates and sorts keys in canonical
 * order before acquiring locks, releasing them in reverse order upon {@link AutoCloseable#close()}.
 */
public final class OrderedMultiLockAcquirer {

    public final class MultiLockHandle implements AutoCloseable {
        private final List<String> acquiredKeys;
        private final List<ReentrantLock> acquiredLocks;
        private boolean released;

        private MultiLockHandle(List<String> acquiredKeys, List<ReentrantLock> acquiredLocks) {
            this.acquiredKeys = acquiredKeys;
            this.acquiredLocks = acquiredLocks;
        }

        public List<String> acquiredKeys() {
            return acquiredKeys;
        }

        @Override
        public void close() {
            if (!released) {
                released = true;
                for (int i = acquiredLocks.size() - 1; i >= 0; i--) {
                    acquiredLocks.get(i).unlock();
                }
            }
        }
    }

    private final ConcurrentHashMap<String, ReentrantLock> lockTable = new ConcurrentHashMap<>();

    public MultiLockHandle acquireAll(Collection<String> keys) {
        Objects.requireNonNull(keys, "keys cannot be null");
        TreeSet<String> ordered = new TreeSet<>();
        for (String k : keys) {
            Objects.requireNonNull(k, "key element cannot be null");
            ordered.add(k);
        }
        List<String> sortedKeys = List.copyOf(ordered);
        List<ReentrantLock> acquired = new ArrayList<>(sortedKeys.size());
        try {
            for (String k : sortedKeys) {
                ReentrantLock lock = lockTable.computeIfAbsent(k, ignored -> new ReentrantLock());
                lock.lock();
                acquired.add(lock);
            }
            return new MultiLockHandle(sortedKeys, acquired);
        } catch (Throwable t) {
            for (int i = acquired.size() - 1; i >= 0; i--) {
                acquired.get(i).unlock();
            }
            throw t;
        }
    }

    public <T> T withLocks(Collection<String> keys, Supplier<T> action) {
        Objects.requireNonNull(action, "action cannot be null");
        try (MultiLockHandle ignored = acquireAll(keys)) {
            return action.get();
        }
    }
}
