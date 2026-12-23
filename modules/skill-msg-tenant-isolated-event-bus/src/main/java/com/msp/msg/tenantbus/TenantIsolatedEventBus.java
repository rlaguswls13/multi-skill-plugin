package com.msp.msg.tenantbus;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Pure Java 21 multi-tenant isolated event bus with per-tenant publish quota enforcement.
 */
public final class TenantIsolatedEventBus<T> {

    private final long maxEventsPerTenant;
    private final Map<String, List<Consumer<T>>> subscribers = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> publishedCounts = new ConcurrentHashMap<>();

    public TenantIsolatedEventBus(long maxEventsPerTenant) {
        if (maxEventsPerTenant <= 0) {
            throw new IllegalArgumentException("maxEventsPerTenant must be positive");
        }
        this.maxEventsPerTenant = maxEventsPerTenant;
    }

    public void subscribe(String tenantId, Consumer<T> consumer) {
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        Objects.requireNonNull(consumer, "consumer must not be null");
        subscribers.computeIfAbsent(tenantId, k -> new CopyOnWriteArrayList<>()).add(consumer);
    }

    public boolean publish(String tenantId, T event) {
        Objects.requireNonNull(tenantId, "tenantId must not be null");
        AtomicLong counter = publishedCounts.computeIfAbsent(tenantId, k -> new AtomicLong(0));
        long next = counter.incrementAndGet();
        if (next > maxEventsPerTenant) {
            counter.decrementAndGet();
            return false;
        }
        for (Consumer<T> sub : subscribers.getOrDefault(tenantId, List.of())) {
            sub.accept(event);
        }
        return true;
    }

    public long publishedCount(String tenantId) {
        AtomicLong c = publishedCounts.get(tenantId);
        return c == null ? 0L : c.get();
    }

    public void resetQuota(String tenantId) {
        publishedCounts.remove(tenantId);
    }
}
