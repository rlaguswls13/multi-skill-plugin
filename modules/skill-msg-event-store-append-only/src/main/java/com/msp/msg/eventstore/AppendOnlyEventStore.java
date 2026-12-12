package com.msp.msg.eventstore;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe, zero-dependency, optimistic-concurrency append-only event store.
 *
 * <p>Events are immutable once appended. Each event receives a strictly monotonic
 * {@code globalSequence} (1-based across all streams) and a strictly monotonic
 * {@code streamVersion} (1-based within its stream).
 */
public final class AppendOnlyEventStore {

    /** Pass as {@code expectedVersion} to skip optimistic concurrency checks. */
    public static final long EXPECTED_VERSION_ANY = -1L;

    /** Pass as {@code expectedVersion} when creating a brand-new stream. */
    public static final long EXPECTED_VERSION_NEW_STREAM = 0L;

    private final Clock clock;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final List<StoredEvent> globalLog = new ArrayList<>();
    private final Map<String, List<StoredEvent>> streams = new HashMap<>();

    public AppendOnlyEventStore() {
        this(Clock.systemUTC());
    }

    public AppendOnlyEventStore(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Atomically appends one or more events to {@code streamId} if the stream's current
     * version matches {@code expectedVersion} (or {@link #EXPECTED_VERSION_ANY}).
     *
     * @throws OptimisticConcurrencyException if the stream version conflicts
     */
    public List<StoredEvent> append(String streamId, long expectedVersion, List<EventData> events) {
        validateStreamId(streamId);
        if (expectedVersion < EXPECTED_VERSION_ANY) {
            throw new IllegalArgumentException("expectedVersion must be >= -1");
        }
        Objects.requireNonNull(events, "events must not be null");
        if (events.isEmpty()) {
            throw new IllegalArgumentException("events must not be empty");
        }
        for (EventData event : events) {
            Objects.requireNonNull(event, "event element must not be null");
        }

        lock.writeLock().lock();
        try {
            List<StoredEvent> stream = streams.get(streamId);
            long actualVersion = stream == null ? 0L : stream.size();
            if (expectedVersion != EXPECTED_VERSION_ANY && actualVersion != expectedVersion) {
                throw new OptimisticConcurrencyException(streamId, expectedVersion, actualVersion);
            }

            if (stream == null) {
                stream = new ArrayList<>();
                streams.put(streamId, stream);
            }

            List<StoredEvent> appended = new ArrayList<>(events.size());
            Instant now = clock.instant();
            long nextGlobal = globalLog.size();
            long nextVersion = actualVersion;

            for (EventData data : events) {
                nextGlobal++;
                nextVersion++;
                StoredEvent stored = new StoredEvent(
                        nextGlobal,
                        streamId,
                        nextVersion,
                        data.eventType(),
                        data.payload(),
                        data.metadata(),
                        now
                );
                globalLog.add(stored);
                stream.add(stored);
                appended.add(stored);
            }

            return List.copyOf(appended);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Reads all events from {@code streamId} starting at version 1.
     */
    public List<StoredEvent> readStream(String streamId) {
        return readStream(streamId, 1L);
    }

    /**
     * Reads events from {@code streamId} with {@code streamVersion >= fromVersion}.
     */
    public List<StoredEvent> readStream(String streamId, long fromVersion) {
        validateStreamId(streamId);
        if (fromVersion < 1L) {
            throw new IllegalArgumentException("fromVersion must be >= 1");
        }

        lock.readLock().lock();
        try {
            List<StoredEvent> stream = streams.get(streamId);
            if (stream == null || fromVersion > stream.size()) {
                return List.of();
            }
            int startIndex = (int) (fromVersion - 1);
            return List.copyOf(stream.subList(startIndex, stream.size()));
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Reads all events across all streams with {@code globalSequence >= fromGlobalSeq}.
     */
    public List<StoredEvent> readAll(long fromGlobalSeq) {
        return readAll(fromGlobalSeq, Integer.MAX_VALUE);
    }

    /**
     * Reads up to {@code limit} events across all streams with {@code globalSequence >= fromGlobalSeq}.
     */
    public List<StoredEvent> readAll(long fromGlobalSeq, int limit) {
        if (fromGlobalSeq < 1L) {
            throw new IllegalArgumentException("fromGlobalSeq must be >= 1");
        }
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be >= 1");
        }

        lock.readLock().lock();
        try {
            if (fromGlobalSeq > globalLog.size()) {
                return List.of();
            }
            int startIndex = (int) (fromGlobalSeq - 1);
            int endIndex = (int) Math.min((long) startIndex + limit, globalLog.size());
            return List.copyOf(globalLog.subList(startIndex, endIndex));
        } finally {
            lock.readLock().unlock();
        }
    }

    public long currentStreamVersion(String streamId) {
        validateStreamId(streamId);
        lock.readLock().lock();
        try {
            List<StoredEvent> stream = streams.get(streamId);
            return stream == null ? 0L : stream.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    public long latestGlobalSequence() {
        lock.readLock().lock();
        try {
            return globalLog.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    public long totalEventCount() {
        return latestGlobalSequence();
    }

    private static void validateStreamId(String streamId) {
        if (streamId == null || streamId.isBlank()) {
            throw new IllegalArgumentException("streamId must not be blank");
        }
    }
}
