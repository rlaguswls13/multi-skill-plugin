package com.msp.conc.vtpin;

import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Pure Java 21 ReentrantLock-based pinning-free critical-section guard for Java 21 Virtual Threads.
 */
public final class VirtualThreadLockGuard {

    private final ReentrantLock globalLock = new ReentrantLock();
    private final ConcurrentHashMap<String, ReentrantLock> keyedLocks = new ConcurrentHashMap<>();

    public <T> T callLocked(Callable<T> action) {
        Objects.requireNonNull(action, "action must not be null");
        globalLock.lock();
        try {
            return action.call();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Locked action failed", e);
        } finally {
            globalLock.unlock();
        }
    }

    public void runLocked(Runnable action) {
        callLocked(() -> {
            action.run();
            return null;
        });
    }

    public <T> T callKeyedLocked(String key, Callable<T> action) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(action, "action must not be null");
        ReentrantLock lock = keyedLocks.computeIfAbsent(key, k -> new ReentrantLock());
        lock.lock();
        try {
            return action.call();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Keyed locked action failed for " + key, e);
        } finally {
            lock.unlock();
        }
    }

    public int trackedKeyCount() {
        return keyedLocks.size();
    }
}
