package com.msp.msg.splitter;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Thread-safe correlation-ID chunk aggregator.
 *
 * <p>Reassembles out-of-order {@link MessageChunk} messages in strict {@code 1..totalCount} order,
 * guards against duplicate chunks and late arrivals after completion, and supports configurable
 * timeout policies (partial emission or discard) with an injectable {@link Clock}.
 *
 * @param <T> item type
 */
public final class MessageAggregator<T> {

    private static final class PendingGroup<T> {
        final String correlationId;
        final int totalCount;
        final Instant firstArrival;
        final TreeMap<Integer, MessageChunk<T>> chunks = new TreeMap<>();
        final Map<String, String> mergedHeaders = new LinkedHashMap<>();

        PendingGroup(String correlationId, int totalCount, Instant firstArrival) {
            this.correlationId = correlationId;
            this.totalCount = totalCount;
            this.firstArrival = firstArrival;
        }
    }

    private final Map<String, PendingGroup<T>> pending = new LinkedHashMap<>();
    private final Set<String> completedIds = new LinkedHashSet<>();
    private final Duration timeout;
    private final boolean emitPartialOnTimeout;
    private final int maxCompletedHistory;
    private final Clock clock;

    private MessageAggregator(
            Duration timeout,
            boolean emitPartialOnTimeout,
            int maxCompletedHistory,
            Clock clock
    ) {
        this.timeout = timeout;
        this.emitPartialOnTimeout = emitPartialOnTimeout;
        this.maxCompletedHistory = maxCompletedHistory;
        this.clock = clock;
    }

    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    public synchronized ChunkAcceptResult<T> accept(MessageChunk<T> chunk) {
        Objects.requireNonNull(chunk, "chunk must not be null");
        String corrId = chunk.correlationId();

        if (completedIds.contains(corrId)) {
            return new ChunkAcceptResult<>(ChunkAcceptResult.Status.ALREADY_COMPLETED, Optional.empty());
        }

        Instant now = clock.instant();
        PendingGroup<T> group = pending.get(corrId);
        if (group == null) {
            group = new PendingGroup<>(corrId, chunk.totalCount(), now);
            pending.put(corrId, group);
        } else if (group.totalCount != chunk.totalCount()) {
            throw new IllegalArgumentException(
                    "Conflicting totalCount for correlationId '" + corrId + "': expected "
                            + group.totalCount + ", got " + chunk.totalCount());
        }

        if (group.chunks.containsKey(chunk.sequenceNumber())) {
            return new ChunkAcceptResult<>(ChunkAcceptResult.Status.DUPLICATE_IGNORED, Optional.empty());
        }

        group.chunks.put(chunk.sequenceNumber(), chunk);
        group.mergedHeaders.putAll(chunk.headers());

        if (group.chunks.size() == group.totalCount) {
            pending.remove(corrId);
            recordCompleted(corrId);
            AggregatedMessage<T> aggregated = buildAggregated(group, true, false, now);
            return new ChunkAcceptResult<>(ChunkAcceptResult.Status.COMPLETED, Optional.of(aggregated));
        }

        return new ChunkAcceptResult<>(ChunkAcceptResult.Status.ACCEPTED, Optional.empty());
    }

    /**
     * Expires all pending groups whose age from first chunk arrival is {@code >= timeout}.
     * If {@code emitPartialOnTimeout} is enabled, returns partial {@link AggregatedMessage} instances
     * ordered by sequence number; otherwise discards them and returns an empty list.
     */
    public synchronized List<AggregatedMessage<T>> expireTimedOut() {
        Instant now = clock.instant();
        List<AggregatedMessage<T>> expired = new ArrayList<>();
        Iterator<Map.Entry<String, PendingGroup<T>>> it = pending.entrySet().iterator();

        while (it.hasNext()) {
            PendingGroup<T> group = it.next().getValue();
            if (!now.isBefore(group.firstArrival.plus(timeout))) {
                it.remove();
                recordCompleted(group.correlationId);
                if (emitPartialOnTimeout) {
                    expired.add(buildAggregated(group, false, true, now));
                }
            }
        }
        return List.copyOf(expired);
    }

    public synchronized int pendingGroupCount() {
        return pending.size();
    }

    public synchronized int receivedChunkCount(String correlationId) {
        PendingGroup<T> group = pending.get(correlationId);
        return group == null ? 0 : group.chunks.size();
    }

    private AggregatedMessage<T> buildAggregated(
            PendingGroup<T> group,
            boolean complete,
            boolean timedOut,
            Instant completedAt
    ) {
        List<T> allItems = new ArrayList<>();
        for (MessageChunk<T> chunk : group.chunks.values()) {
            allItems.addAll(chunk.items());
        }
        return new AggregatedMessage<>(
                group.correlationId,
                allItems,
                group.totalCount,
                group.chunks.size(),
                complete,
                timedOut,
                group.mergedHeaders,
                completedAt
        );
    }

    private void recordCompleted(String corrId) {
        completedIds.add(corrId);
        if (completedIds.size() > maxCompletedHistory) {
            Iterator<String> it = completedIds.iterator();
            if (it.hasNext()) {
                it.next();
                it.remove();
            }
        }
    }

    public static final class Builder<T> {
        private Duration timeout = Duration.ofMinutes(5);
        private boolean emitPartialOnTimeout = true;
        private int maxCompletedHistory = 10_000;
        private Clock clock = Clock.systemUTC();

        private Builder() {
        }

        public Builder<T> timeout(Duration timeout) {
            Objects.requireNonNull(timeout, "timeout must not be null");
            if (timeout.isNegative() || timeout.isZero()) {
                throw new IllegalArgumentException("timeout must be positive");
            }
            this.timeout = timeout;
            return this;
        }

        public Builder<T> emitPartialOnTimeout(boolean emitPartialOnTimeout) {
            this.emitPartialOnTimeout = emitPartialOnTimeout;
            return this;
        }

        public Builder<T> maxCompletedHistory(int maxCompletedHistory) {
            if (maxCompletedHistory < 1) {
                throw new IllegalArgumentException("maxCompletedHistory must be >= 1");
            }
            this.maxCompletedHistory = maxCompletedHistory;
            return this;
        }

        public Builder<T> clock(Clock clock) {
            this.clock = Objects.requireNonNull(clock, "clock must not be null");
            return this;
        }

        public MessageAggregator<T> build() {
            return new MessageAggregator<>(timeout, emitPartialOnTimeout, maxCompletedHistory, clock);
        }
    }
}
