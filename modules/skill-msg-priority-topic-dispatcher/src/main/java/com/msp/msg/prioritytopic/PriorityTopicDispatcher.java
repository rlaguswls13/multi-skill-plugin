package com.msp.msg.prioritytopic;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Pure Java priority-ordered topic message dispatcher.
 * Higher integer priority values are dequeued first; equal priorities preserve FIFO sequence order.
 */
public final class PriorityTopicDispatcher<T> {

    public record PrioritizedMessage<T>(String topic, int priority, long sequence, T payload) {}

    private final AtomicLong seqGen = new AtomicLong();
    private final Map<String, PriorityQueue<PrioritizedMessage<T>>> queues = new LinkedHashMap<>();

    private static final Comparator<PrioritizedMessage<?>> ORDER =
            Comparator.<PrioritizedMessage<?>>comparingInt(PrioritizedMessage::priority).reversed()
                    .thenComparingLong(PrioritizedMessage::sequence);

    public synchronized void publish(String topic, int priority, T payload) {
        if (topic == null || topic.isBlank()) throw new IllegalArgumentException("topic blank");
        Objects.requireNonNull(payload, "payload");
        queues.computeIfAbsent(topic, k -> new PriorityQueue<>(ORDER))
                .add(new PrioritizedMessage<>(topic, priority, seqGen.incrementAndGet(), payload));
    }

    public synchronized Optional<PrioritizedMessage<T>> poll(String topic) {
        PriorityQueue<PrioritizedMessage<T>> q = queues.get(topic);
        return q == null ? Optional.empty() : Optional.ofNullable(q.poll());
    }

    public int drainTopic(String topic, int maxCount, Consumer<PrioritizedMessage<T>> consumer) {
        Objects.requireNonNull(consumer, "consumer");
        if (maxCount <= 0) throw new IllegalArgumentException("maxCount must be > 0");
        int count = 0;
        while (count < maxCount) {
            Optional<PrioritizedMessage<T>> next = poll(topic);
            if (next.isEmpty()) break;
            consumer.accept(next.get());
            count++;
        }
        return count;
    }

    public synchronized int pendingCount(String topic) {
        PriorityQueue<PrioritizedMessage<T>> q = queues.get(topic);
        return q == null ? 0 : q.size();
    }
}
