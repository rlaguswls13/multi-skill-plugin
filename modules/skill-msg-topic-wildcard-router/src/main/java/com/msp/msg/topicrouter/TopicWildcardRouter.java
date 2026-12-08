package com.msp.msg.topicrouter;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Thread-safe AMQP/MQTT style hierarchical topic wildcard router.
 *
 * <p>Supports {@code *} (single segment) and {@code #} (zero or more segments) subscriptions,
 * with configurable segment delimiter (defaults to {@code '.'}).</p>
 */
public final class TopicWildcardRouter<T> {

    public record Subscription<T>(String id, TopicPattern pattern, Consumer<TopicMessage<T>> handler) {
    }

    private final char delimiter;
    private final CopyOnWriteArrayList<Subscription<T>> subscriptions = new CopyOnWriteArrayList<>();
    private final AtomicLong idSeq = new AtomicLong(0);

    public TopicWildcardRouter() {
        this(TopicPattern.DEFAULT_DELIMITER);
    }

    public TopicWildcardRouter(char delimiter) {
        this.delimiter = delimiter;
    }

    /**
     * Static convenience check for dot-delimited topic wildcard matching.
     */
    public static boolean matches(String pattern, String topic) {
        return new TopicPattern(pattern).matches(topic);
    }

    /**
     * Registers a handler for the given wildcard pattern and returns its unique subscription ID.
     */
    public String subscribe(String pattern, Consumer<TopicMessage<T>> handler) {
        Objects.requireNonNull(handler, "handler must not be null");
        TopicPattern compiled = new TopicPattern(pattern, delimiter);
        String id = "sub-" + idSeq.incrementAndGet();
        subscriptions.add(new Subscription<>(id, compiled, handler));
        return id;
    }

    /**
     * Removes a subscription by its ID.
     */
    public boolean unsubscribe(String subscriptionId) {
        if (subscriptionId == null || subscriptionId.isBlank()) {
            return false;
        }
        return subscriptions.removeIf(s -> s.id().equals(subscriptionId));
    }

    /**
     * Returns all subscriptions matching the given concrete topic.
     */
    public List<Subscription<T>> match(String topic) {
        TopicPattern.splitAndValidate(topic, delimiter, "topic");
        return subscriptions.stream()
                .filter(sub -> sub.pattern().matches(topic))
                .toList();
    }

    /**
     * Publishes a payload to the given concrete topic and dispatches to all matching handlers.
     *
     * @return number of matched handlers invoked
     */
    public int publish(String topic, T payload) {
        TopicMessage<T> message = new TopicMessage<>(topic, payload);
        List<Subscription<T>> matched = match(topic);
        for (Subscription<T> sub : matched) {
            sub.handler().accept(message);
        }
        return matched.size();
    }

    public int subscriptionCount() {
        return subscriptions.size();
    }
}
