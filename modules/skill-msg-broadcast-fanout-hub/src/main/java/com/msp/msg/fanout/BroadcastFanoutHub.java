package com.msp.msg.fanout;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Pure Java fault-isolated broadcast fan-out hub.
 * Delivers each published message to all registered subscribers without allowing one failing
 * subscriber to block delivery to others.
 */
public final class BroadcastFanoutHub<T> {

    public record DeliveryReport(int deliveredCount, Map<String, Throwable> failures) {
        public DeliveryReport {
            failures = Collections.unmodifiableMap(new LinkedHashMap<>(failures));
        }

        public boolean allSucceeded() {
            return failures.isEmpty();
        }
    }

    private final Map<String, Consumer<T>> subscribers = new LinkedHashMap<>();

    public synchronized void subscribe(String subscriberId, Consumer<T> handler) {
        if (subscriberId == null || subscriberId.isBlank()) throw new IllegalArgumentException("subscriberId blank");
        Objects.requireNonNull(handler, "handler");
        subscribers.put(subscriberId, handler);
    }

    public synchronized boolean unsubscribe(String subscriberId) {
        return subscribers.remove(subscriberId) != null;
    }

    public DeliveryReport broadcast(T message) {
        Objects.requireNonNull(message, "message");
        Map<String, Consumer<T>> snapshot;
        synchronized (this) {
            snapshot = new LinkedHashMap<>(subscribers);
        }
        int delivered = 0;
        Map<String, Throwable> failures = new LinkedHashMap<>();
        for (var entry : snapshot.entrySet()) {
            try {
                entry.getValue().accept(message);
                delivered++;
            } catch (Throwable t) {
                failures.put(entry.getKey(), t);
            }
        }
        return new DeliveryReport(delivered, failures);
    }

    public synchronized int subscriberCount() {
        return subscribers.size();
    }
}
