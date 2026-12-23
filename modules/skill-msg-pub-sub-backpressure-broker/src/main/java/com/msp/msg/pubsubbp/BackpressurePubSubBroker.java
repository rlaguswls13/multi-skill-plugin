package com.msp.msg.pubsubbp;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory Pub/Sub broker with per-subscriber bounded queues and configurable overflow drop policies.
 */
public final class BackpressurePubSubBroker<T> {

    public enum DropPolicy { DROP_OLDEST, DROP_NEWEST }

    public static final class Subscription<T> {
        private final int capacity;
        private final DropPolicy policy;
        private final Deque<T> queue = new ArrayDeque<>();
        private final AtomicLong droppedCount = new AtomicLong(0);

        Subscription(int capacity, DropPolicy policy) {
            this.capacity = capacity;
            this.policy = policy;
        }

        synchronized boolean enqueue(T message) {
            if (queue.size() >= capacity) {
                if (policy == DropPolicy.DROP_NEWEST) {
                    droppedCount.incrementAndGet();
                    return false;
                }
                queue.pollFirst();
                droppedCount.incrementAndGet();
            }
            queue.addLast(message);
            return true;
        }

        public synchronized Optional<T> poll() {
            return Optional.ofNullable(queue.pollFirst());
        }

        public synchronized int queuedSize() {
            return queue.size();
        }

        public long droppedCount() {
            return droppedCount.get();
        }
    }

    private final Map<String, Map<String, Subscription<T>>> topics = new ConcurrentHashMap<>();

    public Subscription<T> subscribe(String topic, String subscriberId, int capacity, DropPolicy policy) {
        Objects.requireNonNull(topic, "topic must not be null");
        Objects.requireNonNull(subscriberId, "subscriberId must not be null");
        Objects.requireNonNull(policy, "policy must not be null");
        if (capacity <= 0) throw new IllegalArgumentException("capacity must be > 0");
        Subscription<T> sub = new Subscription<>(capacity, policy);
        topics.computeIfAbsent(topic, k -> new ConcurrentHashMap<>()).put(subscriberId, sub);
        return sub;
    }

    public int publish(String topic, T message) {
        Objects.requireNonNull(message, "message must not be null");
        Map<String, Subscription<T>> subs = topics.get(topic);
        if (subs == null) return 0;
        int accepted = 0;
        for (Subscription<T> sub : subs.values()) {
            if (sub.enqueue(message)) accepted++;
        }
        return accepted;
    }
}
