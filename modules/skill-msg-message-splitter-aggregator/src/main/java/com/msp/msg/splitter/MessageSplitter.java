package com.msp.msg.splitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Splits large batch payloads into correlated {@link MessageChunk} messages with
 * {@code correlationId}, 1-based {@code sequenceNumber}, and {@code totalCount}.
 */
public final class MessageSplitter {

    private final int chunkSize;

    public MessageSplitter(int chunkSize) {
        if (chunkSize < 1) {
            throw new IllegalArgumentException("chunkSize must be >= 1, got: " + chunkSize);
        }
        this.chunkSize = chunkSize;
    }

    public int chunkSize() {
        return chunkSize;
    }

    public <T> List<MessageChunk<T>> split(String correlationId, List<T> items) {
        return split(correlationId, items, this.chunkSize, Map.of());
    }

    public <T> List<MessageChunk<T>> split(String correlationId, List<T> items, Map<String, String> headers) {
        return split(correlationId, items, this.chunkSize, headers);
    }

    public static <T> List<MessageChunk<T>> split(String correlationId, List<T> items, int chunkSize) {
        return split(correlationId, items, chunkSize, Map.of());
    }

    public static <T> List<MessageChunk<T>> split(
            String correlationId,
            List<T> items,
            int chunkSize,
            Map<String, String> headers
    ) {
        if (correlationId == null || correlationId.isBlank()) {
            throw new IllegalArgumentException("correlationId must not be blank");
        }
        Objects.requireNonNull(items, "items must not be null");
        if (items.isEmpty()) {
            throw new IllegalArgumentException("items must not be empty");
        }
        if (chunkSize < 1) {
            throw new IllegalArgumentException("chunkSize must be >= 1, got: " + chunkSize);
        }
        Map<String, String> safeHeaders = headers == null ? Map.of() : headers;
        int totalChunks = (items.size() + chunkSize - 1) / chunkSize;
        List<MessageChunk<T>> chunks = new ArrayList<>(totalChunks);

        for (int i = 0; i < totalChunks; i++) {
            int from = i * chunkSize;
            int to = Math.min(from + chunkSize, items.size());
            chunks.add(new MessageChunk<>(
                    correlationId,
                    i + 1,
                    totalChunks,
                    items.subList(from, to),
                    safeHeaders
            ));
        }
        return List.copyOf(chunks);
    }
}
