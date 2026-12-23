package com.msp.cloud.warmup;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Pure Java 21 parallel hot-key cache warm-up orchestrator with readiness gate.
 */
public final class CacheWarmupOrchestrator<K, V> {

    public record WarmupReport(int totalKeys, int succeeded, int failed, boolean ready) {
    }

    private final double minSuccessRatioForReady;
    private final AtomicBoolean ready = new AtomicBoolean(false);

    public CacheWarmupOrchestrator(double minSuccessRatioForReady) {
        if (minSuccessRatioForReady < 0.0 || minSuccessRatioForReady > 1.0) {
            throw new IllegalArgumentException("minSuccessRatioForReady must be in [0, 1]");
        }
        this.minSuccessRatioForReady = minSuccessRatioForReady;
    }

    public WarmupReport warmUp(List<K> hotKeys, Function<K, V> loader, BiConsumer<K, V> cachePut) {
        Objects.requireNonNull(hotKeys, "hotKeys must not be null");
        Objects.requireNonNull(loader, "loader must not be null");
        Objects.requireNonNull(cachePut, "cachePut must not be null");

        if (hotKeys.isEmpty()) {
            ready.set(true);
            return new WarmupReport(0, 0, 0, true);
        }

        int succeeded = 0;
        int failed = 0;
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Boolean>> futures = new ArrayList<>(hotKeys.size());
            for (K key : hotKeys) {
                Callable<Boolean> task = () -> {
                    V val = loader.apply(key);
                    cachePut.accept(key, val);
                    return true;
                };
                futures.add(exec.submit(task));
            }
            for (Future<Boolean> f : futures) {
                try {
                    if (Boolean.TRUE.equals(f.get())) {
                        succeeded++;
                    } else {
                        failed++;
                    }
                } catch (Exception e) {
                    failed++;
                }
            }
        }
        double ratio = (double) succeeded / hotKeys.size();
        boolean isReady = ratio >= minSuccessRatioForReady;
        ready.set(isReady);
        return new WarmupReport(hotKeys.size(), succeeded, failed, isReady);
    }

    public boolean isReady() {
        return ready.get();
    }
}
