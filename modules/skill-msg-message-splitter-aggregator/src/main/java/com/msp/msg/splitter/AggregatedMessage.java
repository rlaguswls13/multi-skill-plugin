package com.msp.msg.splitter;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Reassembled batch message produced by {@link MessageAggregator} upon completion or timeout.
 *
 * @param <T> item type
 */
public record AggregatedMessage<T>(
        String correlationId,
        List<T> items,
        int totalChunks,
        int receivedChunks,
        boolean complete,
        boolean timedOut,
        Map<String, String> headers,
        Instant completedAt
) {
    public AggregatedMessage {
        items = List.copyOf(items);
        Map<String, String> copy = new LinkedHashMap<>();
        if (headers != null) {
            copy.putAll(headers);
        }
        headers = Collections.unmodifiableMap(copy);
        Objects.requireNonNull(completedAt, "completedAt must not be null");
    }
}
