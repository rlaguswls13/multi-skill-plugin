package com.msp.msg.splitter;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable correlated chunk produced by {@link MessageSplitter} and consumed by {@link MessageAggregator}.
 *
 * @param <T> item type
 */
public record MessageChunk<T>(
        String correlationId,
        int sequenceNumber,
        int totalCount,
        List<T> items,
        Map<String, String> headers
) {
    public MessageChunk {
        if (correlationId == null || correlationId.isBlank()) {
            throw new IllegalArgumentException("correlationId must not be blank");
        }
        if (totalCount < 1) {
            throw new IllegalArgumentException("totalCount must be >= 1, got: " + totalCount);
        }
        if (sequenceNumber < 1 || sequenceNumber > totalCount) {
            throw new IllegalArgumentException(
                    "sequenceNumber must be within [1.." + totalCount + "], got: " + sequenceNumber);
        }
        Objects.requireNonNull(items, "items must not be null");
        items = List.copyOf(items);

        Map<String, String> copy = new LinkedHashMap<>();
        if (headers != null) {
            copy.putAll(headers);
        }
        headers = Collections.unmodifiableMap(copy);
    }
}
