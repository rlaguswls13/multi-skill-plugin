package com.msp.conc.batchloader;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Pure Java DataLoader-style coalescing batch loader.
 * Queues individual key lookups, deduplicates identical keys within a batch,
 * and dispatches them in a single bulk fetch call on {@link #dispatch()}.
 */
public final class CoalescingBatchLoader<K, V> {

    private final int maxBatchSize;
    private final Function<List<K>, Map<K, V>> batchFetcher;
    private final Map<K, CompletableFuture<V>> pending = new LinkedHashMap<>();

    public CoalescingBatchLoader(int maxBatchSize, Function<List<K>, Map<K, V>> batchFetcher) {
        if (maxBatchSize <= 0) throw new IllegalArgumentException("maxBatchSize must be > 0");
        this.maxBatchSize = maxBatchSize;
        this.batchFetcher = Objects.requireNonNull(batchFetcher, "batchFetcher");
    }

    public CompletableFuture<V> load(K key) {
        Objects.requireNonNull(key, "key");
        CompletableFuture<V> future;
        Map<K, CompletableFuture<V>> toDispatch = null;
        synchronized (this) {
            future = pending.computeIfAbsent(key, k -> new CompletableFuture<>());
            if (pending.size() >= maxBatchSize) {
                toDispatch = new LinkedHashMap<>(pending);
                pending.clear();
            }
        }
        if (toDispatch != null) {
            executeBatch(toDispatch);
        }
        return future;
    }

    public int dispatch() {
        Map<K, CompletableFuture<V>> toDispatch;
        synchronized (this) {
            if (pending.isEmpty()) return 0;
            toDispatch = new LinkedHashMap<>(pending);
            pending.clear();
        }
        executeBatch(toDispatch);
        return toDispatch.size();
    }

    private void executeBatch(Map<K, CompletableFuture<V>> batch) {
        List<K> keys = new ArrayList<>(batch.keySet());
        try {
            Map<K, V> results = Objects.requireNonNull(batchFetcher.apply(keys), "batchFetcher returned null");
            for (var entry : batch.entrySet()) {
                entry.getValue().complete(results.get(entry.getKey()));
            }
        } catch (Throwable t) {
            for (CompletableFuture<V> f : batch.values()) {
                f.completeExceptionally(t);
            }
        }
    }
}
