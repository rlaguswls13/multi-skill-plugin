package com.msp.msg.snapshot;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-safe aggregate snapshot store with interval snapshot policy, point-in-time loading
 * (latest snapshot at or before a target version), and automatic/manual last-N retention.
 *
 * @param <T> aggregate state type
 */
public final class AggregateSnapshotManager<T> {

    private final int maxSnapshotsPerAggregate;
    private final Clock clock;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final Map<String, NavigableMap<Long, AggregateSnapshot<T>>> store = new HashMap<>();

    /**
     * Creates a snapshot manager retaining unlimited snapshots per aggregate using UTC clock.
     */
    public AggregateSnapshotManager() {
        this(Integer.MAX_VALUE, Clock.systemUTC());
    }

    /**
     * Creates a snapshot manager automatically retaining at most {@code maxSnapshotsPerAggregate}
     * newest snapshots per aggregate.
     */
    public AggregateSnapshotManager(int maxSnapshotsPerAggregate) {
        this(maxSnapshotsPerAggregate, Clock.systemUTC());
    }

    /**
     * Creates a snapshot manager with explicit retention limit and injectable {@link Clock}.
     */
    public AggregateSnapshotManager(int maxSnapshotsPerAggregate, Clock clock) {
        if (maxSnapshotsPerAggregate < 1) {
            throw new IllegalArgumentException("maxSnapshotsPerAggregate must be >= 1");
        }
        this.maxSnapshotsPerAggregate = maxSnapshotsPerAggregate;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Evaluates whether a new snapshot should be taken given the aggregate's current version,
     * the last snapshot's version (0 if none), and the snapshot interval.
     */
    public static boolean shouldSnapshot(long currentVersion, long lastSnapshotVersion, long interval) {
        if (currentVersion < 0L) {
            throw new IllegalArgumentException("currentVersion must be >= 0");
        }
        if (lastSnapshotVersion < 0L) {
            throw new IllegalArgumentException("lastSnapshotVersion must be >= 0");
        }
        if (interval < 1L) {
            throw new IllegalArgumentException("interval must be >= 1");
        }
        return currentVersion > lastSnapshotVersion
                && (currentVersion - lastSnapshotVersion) >= interval;
    }

    /**
     * Saves a snapshot for {@code aggregateId} at {@code version} and enforces last-N retention.
     */
    public AggregateSnapshot<T> save(String aggregateId, long version, T state) {
        validateAggregateId(aggregateId);
        if (version < 1L) {
            throw new IllegalArgumentException("version must be >= 1");
        }
        Objects.requireNonNull(state, "state must not be null");

        AggregateSnapshot<T> snapshot = new AggregateSnapshot<>(aggregateId, version, state, clock.instant());
        lock.writeLock().lock();
        try {
            NavigableMap<Long, AggregateSnapshot<T>> versions =
                    store.computeIfAbsent(aggregateId, k -> new TreeMap<>());
            versions.put(version, snapshot);
            while (versions.size() > maxSnapshotsPerAggregate) {
                versions.pollFirstEntry();
            }
            return snapshot;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Loads the newest snapshot for {@code aggregateId}, if any exists.
     */
    public Optional<AggregateSnapshot<T>> loadLatest(String aggregateId) {
        validateAggregateId(aggregateId);
        lock.readLock().lock();
        try {
            NavigableMap<Long, AggregateSnapshot<T>> versions = store.get(aggregateId);
            if (versions == null || versions.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(versions.lastEntry().getValue());
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Loads the newest snapshot for {@code aggregateId} whose version is {@code <= maxVersion}.
     */
    public Optional<AggregateSnapshot<T>> loadAtOrBefore(String aggregateId, long maxVersion) {
        validateAggregateId(aggregateId);
        if (maxVersion < 0L) {
            throw new IllegalArgumentException("maxVersion must be >= 0");
        }
        lock.readLock().lock();
        try {
            NavigableMap<Long, AggregateSnapshot<T>> versions = store.get(aggregateId);
            if (versions == null || versions.isEmpty()) {
                return Optional.empty();
            }
            Map.Entry<Long, AggregateSnapshot<T>> floor = versions.floorEntry(maxVersion);
            return floor == null ? Optional.empty() : Optional.of(floor.getValue());
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Lists all retained snapshots for {@code aggregateId} ordered by version ascending.
     */
    public List<AggregateSnapshot<T>> listSnapshots(String aggregateId) {
        validateAggregateId(aggregateId);
        lock.readLock().lock();
        try {
            NavigableMap<Long, AggregateSnapshot<T>> versions = store.get(aggregateId);
            if (versions == null || versions.isEmpty()) {
                return List.of();
            }
            return List.copyOf(versions.values());
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Explicitly retains at most {@code keepLastN} newest snapshots for {@code aggregateId}
     * and returns the number of evicted snapshots.
     */
    public int retainLast(String aggregateId, int keepLastN) {
        validateAggregateId(aggregateId);
        if (keepLastN < 0) {
            throw new IllegalArgumentException("keepLastN must be >= 0");
        }
        lock.writeLock().lock();
        try {
            NavigableMap<Long, AggregateSnapshot<T>> versions = store.get(aggregateId);
            if (versions == null || versions.size() <= keepLastN) {
                return 0;
            }
            int evicted = 0;
            while (versions.size() > keepLastN) {
                versions.pollFirstEntry();
                evicted++;
            }
            if (versions.isEmpty()) {
                store.remove(aggregateId);
            }
            return evicted;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Deletes all snapshots for {@code aggregateId}.
     */
    public void deleteAll(String aggregateId) {
        validateAggregateId(aggregateId);
        lock.writeLock().lock();
        try {
            store.remove(aggregateId);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public int snapshotCount(String aggregateId) {
        validateAggregateId(aggregateId);
        lock.readLock().lock();
        try {
            NavigableMap<Long, AggregateSnapshot<T>> versions = store.get(aggregateId);
            return versions == null ? 0 : versions.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    private static void validateAggregateId(String aggregateId) {
        if (aggregateId == null || aggregateId.isBlank()) {
            throw new IllegalArgumentException("aggregateId must not be blank");
        }
    }
}
