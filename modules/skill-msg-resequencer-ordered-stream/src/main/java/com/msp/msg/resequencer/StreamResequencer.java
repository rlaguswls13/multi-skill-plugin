package com.msp.msg.resequencer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Thread-safe per-stream Resequencer (EIP) buffer.
 *
 * <p>Buffers out-of-order sequenced messages per {@code streamKey} and emits contiguous ordered runs
 * immediately as soon as gaps close. Handles duplicate/stale sequence numbers, bounded buffer overflow
 * eviction, and configurable gap-timeout eviction with an injectable {@link Clock}.
 *
 * @param <T> payload type
 */
public final class StreamResequencer<T> {

    private static final class StreamState<T> {
        long nextExpected;
        final TreeMap<Long, SequencedMessage<T>> buffer = new TreeMap<>();
        Instant gapStartedAt;

        StreamState(long initialSequence) {
            this.nextExpected = initialSequence;
        }
    }

    private final Map<String, StreamState<T>> streams = new LinkedHashMap<>();
    private final long initialSequence;
    private final int maxBufferSizePerStream;
    private final Duration gapTimeout;
    private final Clock clock;

    private StreamResequencer(
            long initialSequence,
            int maxBufferSizePerStream,
            Duration gapTimeout,
            Clock clock
    ) {
        this.initialSequence = initialSequence;
        this.maxBufferSizePerStream = maxBufferSizePerStream;
        this.gapTimeout = gapTimeout;
        this.clock = clock;
    }

    public static <T> Builder<T> builder() {
        return new Builder<>();
    }

    /**
     * Offers a sequenced message for {@code streamKey}.
     */
    public synchronized ResequenceResult<T> offer(String streamKey, long sequenceNumber, T payload) {
        if (streamKey == null || streamKey.isBlank()) {
            throw new IllegalArgumentException("streamKey must not be blank");
        }
        if (sequenceNumber < initialSequence) {
            throw new IllegalArgumentException(
                    "sequenceNumber (" + sequenceNumber + ") must be >= initialSequence (" + initialSequence + ")");
        }

        Instant now = clock.instant();
        StreamState<T> state = streams.computeIfAbsent(streamKey, k -> new StreamState<>(initialSequence));

        if (sequenceNumber < state.nextExpected || state.buffer.containsKey(sequenceNumber)) {
            return new ResequenceResult<>(List.of(), true, false, state.nextExpected, state.buffer.size());
        }

        SequencedMessage<T> incoming = new SequencedMessage<>(streamKey, sequenceNumber, payload, now);

        if (sequenceNumber == state.nextExpected) {
            List<SequencedMessage<T>> emitted = new ArrayList<>();
            emitted.add(incoming);
            state.nextExpected++;
            drainContiguous(state, emitted);
            refreshGapStart(state);
            return new ResequenceResult<>(emitted, false, false, state.nextExpected, state.buffer.size());
        }

        // Out-of-order: sequenceNumber > state.nextExpected
        if (state.buffer.isEmpty()) {
            state.gapStartedAt = now;
        }
        state.buffer.put(sequenceNumber, incoming);

        boolean evicted = false;
        List<SequencedMessage<T>> emitted = new ArrayList<>();
        if (state.buffer.size() > maxBufferSizePerStream) {
            evicted = true;
            state.nextExpected = state.buffer.firstKey();
            drainContiguous(state, emitted);
            refreshGapStart(state);
        }

        return new ResequenceResult<>(emitted, false, evicted, state.nextExpected, state.buffer.size());
    }

    /**
     * Evicts timed-out gaps across all streams whose {@code gapStartedAt + gapTimeout <= now},
     * advancing {@code nextExpected} to the earliest buffered sequence and emitting the contiguous run.
     */
    public synchronized List<GapTimeoutEviction<T>> evictTimedOutGaps() {
        Instant now = clock.instant();
        List<GapTimeoutEviction<T>> evictions = new ArrayList<>();

        for (Map.Entry<String, StreamState<T>> entry : streams.entrySet()) {
            String streamKey = entry.getKey();
            StreamState<T> state = entry.getValue();
            if (state.buffer.isEmpty() || state.gapStartedAt == null) {
                continue;
            }
            if (!now.isBefore(state.gapStartedAt.plus(gapTimeout))) {
                long skippedFrom = state.nextExpected;
                long firstBuffered = state.buffer.firstKey();
                long skippedTo = firstBuffered - 1;

                state.nextExpected = firstBuffered;
                List<SequencedMessage<T>> emitted = new ArrayList<>();
                drainContiguous(state, emitted);
                refreshGapStart(state);

                evictions.add(new GapTimeoutEviction<>(
                        streamKey,
                        skippedFrom,
                        skippedTo,
                        emitted,
                        state.nextExpected
                ));
            }
        }
        return List.copyOf(evictions);
    }

    public synchronized long nextExpectedSequence(String streamKey) {
        StreamState<T> state = streams.get(streamKey);
        return state == null ? initialSequence : state.nextExpected;
    }

    public synchronized int bufferedCount(String streamKey) {
        StreamState<T> state = streams.get(streamKey);
        return state == null ? 0 : state.buffer.size();
    }

    public synchronized void resetStream(String streamKey) {
        streams.remove(streamKey);
    }

    private void drainContiguous(StreamState<T> state, List<SequencedMessage<T>> out) {
        while (state.buffer.containsKey(state.nextExpected)) {
            out.add(state.buffer.remove(state.nextExpected));
            state.nextExpected++;
        }
    }

    private void refreshGapStart(StreamState<T> state) {
        if (state.buffer.isEmpty()) {
            state.gapStartedAt = null;
        } else {
            Instant earliest = null;
            for (SequencedMessage<T> msg : state.buffer.values()) {
                if (earliest == null || msg.receivedAt().isBefore(earliest)) {
                    earliest = msg.receivedAt();
                }
            }
            state.gapStartedAt = earliest;
        }
    }

    public static final class Builder<T> {
        private long initialSequence = 1L;
        private int maxBufferSizePerStream = 1024;
        private Duration gapTimeout = Duration.ofSeconds(30);
        private Clock clock = Clock.systemUTC();

        private Builder() {
        }

        public Builder<T> initialSequence(long initialSequence) {
            if (initialSequence < 0) {
                throw new IllegalArgumentException("initialSequence must be >= 0");
            }
            this.initialSequence = initialSequence;
            return this;
        }

        public Builder<T> maxBufferSizePerStream(int maxBufferSizePerStream) {
            if (maxBufferSizePerStream < 1) {
                throw new IllegalArgumentException("maxBufferSizePerStream must be >= 1");
            }
            this.maxBufferSizePerStream = maxBufferSizePerStream;
            return this;
        }

        public Builder<T> gapTimeout(Duration gapTimeout) {
            Objects.requireNonNull(gapTimeout, "gapTimeout must not be null");
            if (gapTimeout.isNegative() || gapTimeout.isZero()) {
                throw new IllegalArgumentException("gapTimeout must be positive");
            }
            this.gapTimeout = gapTimeout;
            return this;
        }

        public Builder<T> clock(Clock clock) {
            this.clock = Objects.requireNonNull(clock, "clock must not be null");
            return this;
        }

        public StreamResequencer<T> build() {
            return new StreamResequencer<>(initialSequence, maxBufferSizePerStream, gapTimeout, clock);
        }
    }
}
