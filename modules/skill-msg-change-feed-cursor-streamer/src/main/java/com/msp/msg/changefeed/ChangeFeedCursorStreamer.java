package com.msp.msg.changefeed;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 cursor-based incremental change feed streamer.
 */
public final class ChangeFeedCursorStreamer<T> {

    public record ChangeEvent<T>(long sequence, String entityId, T payload, Instant timestamp) {
    }

    public record FeedPage<T>(List<ChangeEvent<T>> events, long nextCursor, boolean hasMore) {
    }

    private final List<ChangeEvent<T>> log = new ArrayList<>();

    public synchronized ChangeEvent<T> append(String entityId, T payload, Instant timestamp) {
        Objects.requireNonNull(entityId, "entityId must not be null");
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        long seq = log.size() + 1L;
        ChangeEvent<T> event = new ChangeEvent<>(seq, entityId, payload, timestamp);
        log.add(event);
        return event;
    }

    public synchronized FeedPage<T> poll(long afterCursor, int limit) {
        if (afterCursor < 0) {
            throw new IllegalArgumentException("afterCursor must be >= 0");
        }
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be positive");
        }
        int startIdx = (int) Math.min(afterCursor, log.size());
        int endIdx = Math.min(log.size(), startIdx + limit);
        List<ChangeEvent<T>> slice = List.copyOf(log.subList(startIdx, endIdx));
        long nextCursor = slice.isEmpty() ? afterCursor : slice.get(slice.size() - 1).sequence();
        boolean hasMore = endIdx < log.size();
        return new FeedPage<>(slice, nextCursor, hasMore);
    }

    public synchronized long latestCursor() {
        return log.size();
    }
}
