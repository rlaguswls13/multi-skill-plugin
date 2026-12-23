package com.msp.conc.asyncdedup;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Deduplicates concurrent asynchronous tasks sharing the same idempotency key so only one
 * in-flight execution runs per key and all concurrent callers share its {@link CompletableFuture}.
 */
public final class IdempotentAsyncTaskDedup<K, V> {

    private final ConcurrentHashMap<K, CompletableFuture<V>> inFlight = new ConcurrentHashMap<>();

    public CompletableFuture<V> execute(K key, Supplier<CompletableFuture<V>> taskSupplier) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(taskSupplier, "taskSupplier must not be null");

        CompletableFuture<V> existing = inFlight.get(key);
        if (existing != null) {
            return existing;
        }

        CompletableFuture<V> placeholder = new CompletableFuture<>();
        CompletableFuture<V> raced = inFlight.putIfAbsent(key, placeholder);
        if (raced != null) {
            return raced;
        }

        try {
            CompletableFuture<V> upstream = Objects.requireNonNull(taskSupplier.get(), "taskSupplier returned null");
            upstream.whenComplete((val, err) -> {
                inFlight.remove(key, placeholder);
                if (err != null) {
                    placeholder.completeExceptionally(err);
                } else {
                    placeholder.complete(val);
                }
            });
        } catch (Throwable t) {
            inFlight.remove(key, placeholder);
            placeholder.completeExceptionally(t);
        }
        return placeholder;
    }

    public int inFlightCount() {
        return inFlight.size();
    }
}
