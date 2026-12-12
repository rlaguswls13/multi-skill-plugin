package com.msp.cloud.configbus;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Thread-safe in-memory configuration snapshot diff and hot-reload event bus.
 *
 * <p>Calling {@link #publish(Map)} computes added, modified, and removed keys relative to
 * the previous snapshot, increments the version only when changes exist, and notifies
 * global or key-prefix subscribers with their matching {@link ConfigDiff}.
 */
public final class ConfigHotReloadBus {

    private record Subscription(String keyPrefix, ConfigChangeListener listener) {}

    private final Object publishLock = new Object();
    private final List<Subscription> subscriptions = new CopyOnWriteArrayList<>();

    private volatile Map<String, String> currentSnapshot;
    private volatile long currentVersion;

    /** Creates a bus starting from an empty configuration snapshot at version 0. */
    public ConfigHotReloadBus() {
        this.currentSnapshot = Map.of();
        this.currentVersion = 0L;
    }

    /** Creates a bus pre-seeded with an initial snapshot at version 1. */
    public ConfigHotReloadBus(Map<String, String> initialSnapshot) {
        this.currentSnapshot = copyValidated(initialSnapshot);
        this.currentVersion = 1L;
    }

    /**
     * Publishes a new configuration snapshot, computes the diff against the previous snapshot,
     * updates the active snapshot if changes exist, and notifies matching subscribers.
     */
    public ConfigDiff publish(Map<String, String> newSnapshot) {
        Map<String, String> next = copyValidated(newSnapshot);
        ConfigDiff diff;
        Map<String, String> publishedSnapshot;

        synchronized (publishLock) {
            Map<String, String> prev = this.currentSnapshot;
            Map<String, ConfigChange> changes = computeChanges(prev, next);
            if (changes.isEmpty()) {
                return new ConfigDiff(this.currentVersion, Map.of());
            }
            long nextVersion = this.currentVersion + 1;
            this.currentSnapshot = next;
            this.currentVersion = nextVersion;
            diff = new ConfigDiff(nextVersion, changes);
            publishedSnapshot = next;
        }

        for (Subscription sub : subscriptions) {
            ConfigDiff scoped = diff.filterByPrefix(sub.keyPrefix());
            if (!scoped.isEmpty()) {
                try {
                    sub.listener().onConfigChanged(scoped, publishedSnapshot);
                } catch (RuntimeException ignored) {
                    // Isolate subscriber failures from other listeners
                }
            }
        }
        return diff;
    }

    /**
     * Subscribes to all configuration changes regardless of key prefix.
     */
    public AutoCloseable subscribe(ConfigChangeListener listener) {
        return subscribePrefix("", listener);
    }

    /**
     * Subscribes only to changes whose keys start with {@code keyPrefix} (e.g., {@code "db."}).
     */
    public AutoCloseable subscribePrefix(String keyPrefix, ConfigChangeListener listener) {
        Objects.requireNonNull(keyPrefix, "keyPrefix must not be null");
        Objects.requireNonNull(listener, "listener must not be null");
        Subscription sub = new Subscription(keyPrefix, listener);
        subscriptions.add(sub);
        return () -> subscriptions.remove(sub);
    }

    /** Returns the current immutable configuration snapshot. */
    public Map<String, String> currentSnapshot() {
        return currentSnapshot;
    }

    /** Returns the current monotonically increasing snapshot version. */
    public long currentVersion() {
        return currentVersion;
    }

    /** Looks up a key in the current snapshot. */
    public Optional<String> get(String key) {
        Objects.requireNonNull(key, "key must not be null");
        return Optional.ofNullable(currentSnapshot.get(key));
    }

    private static Map<String, ConfigChange> computeChanges(
            Map<String, String> prev, Map<String, String> next) {
        Map<String, ConfigChange> changes = new LinkedHashMap<>();

        for (Map.Entry<String, String> entry : next.entrySet()) {
            String key = entry.getKey();
            String newVal = entry.getValue();
            if (!prev.containsKey(key)) {
                changes.put(key, new ConfigChange(key, ConfigChangeType.ADDED, null, newVal));
            } else {
                String oldVal = prev.get(key);
                if (!Objects.equals(oldVal, newVal)) {
                    changes.put(key, new ConfigChange(key, ConfigChangeType.MODIFIED, oldVal, newVal));
                }
            }
        }

        for (Map.Entry<String, String> entry : prev.entrySet()) {
            String key = entry.getKey();
            if (!next.containsKey(key)) {
                changes.put(key, new ConfigChange(key, ConfigChangeType.REMOVED, entry.getValue(), null));
            }
        }
        return changes;
    }

    private static Map<String, String> copyValidated(Map<String, String> source) {
        Objects.requireNonNull(source, "snapshot must not be null");
        Map<String, String> copy = new LinkedHashMap<>(source.size());
        for (Map.Entry<String, String> entry : source.entrySet()) {
            String k = entry.getKey();
            String v = entry.getValue();
            if (k == null || k.isBlank()) {
                throw new IllegalArgumentException("Configuration key must not be null or blank");
            }
            if (v == null) {
                throw new IllegalArgumentException("Configuration value for key '" + k + "' must not be null");
            }
            copy.put(k, v);
        }
        return Collections.unmodifiableMap(copy);
    }
}
