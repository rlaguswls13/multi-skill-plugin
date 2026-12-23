package com.msp.msg.ssemux;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Multi-client topic-based Server-Sent Events (SSE) subscription and heartbeat multiplexer.
 */
public final class SseTopicMultiplexer {

    private final Map<String, Map<String, Consumer<String>>> topicSubscribers = new ConcurrentHashMap<>();
    private final AtomicLong eventIdSeq = new AtomicLong(0);

    public void subscribe(String topic, String clientId, Consumer<String> frameSink) {
        Objects.requireNonNull(topic, "topic must not be null");
        Objects.requireNonNull(clientId, "clientId must not be null");
        Objects.requireNonNull(frameSink, "frameSink must not be null");
        topicSubscribers.computeIfAbsent(topic, k -> new ConcurrentHashMap<>()).put(clientId, frameSink);
    }

    public void unsubscribe(String topic, String clientId) {
        Map<String, Consumer<String>> subs = topicSubscribers.get(topic);
        if (subs != null) {
            subs.remove(clientId);
        }
    }

    public int publish(String topic, String eventName, String data) {
        Map<String, Consumer<String>> subs = topicSubscribers.get(topic);
        if (subs == null || subs.isEmpty()) return 0;
        long id = eventIdSeq.incrementAndGet();
        String frame = formatSseFrame(id, eventName, data);
        int delivered = 0;
        for (var e : subs.entrySet()) {
            try {
                e.getValue().accept(frame);
                delivered++;
            } catch (RuntimeException ignored) {
                subs.remove(e.getKey());
            }
        }
        return delivered;
    }

    public int broadcastHeartbeat(String comment) {
        String frame = ": " + (comment == null ? "keep-alive" : comment) + "\n\n";
        int sent = 0;
        for (Map<String, Consumer<String>> subs : topicSubscribers.values()) {
            for (Consumer<String> sink : subs.values()) {
                sink.accept(frame);
                sent++;
            }
        }
        return sent;
    }

    public static String formatSseFrame(long id, String eventName, String data) {
        StringBuilder sb = new StringBuilder();
        sb.append("id: ").append(id).append('\n');
        if (eventName != null && !eventName.isBlank()) {
            sb.append("event: ").append(eventName).append('\n');
        }
        for (String line : (data == null ? "" : data).split("\\R", -1)) {
            sb.append("data: ").append(line).append('\n');
        }
        sb.append('\n');
        return sb.toString();
    }
}
