package com.msp.cloud.killswitch;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe global kill-switch registry for instantly disabling features or subsystems.
 *
 * <p>Supports reason &amp; actor audit metadata, optional TTL auto-expiry using an injectable
 * {@link Clock}, and lifecycle listener callbacks.
 */
public final class KillSwitchRegistry {

    private final Clock clock;
    private final ConcurrentHashMap<String, KillSwitchState> switches = new ConcurrentHashMap<>();
    private final List<KillSwitchListener> listeners = new CopyOnWriteArrayList<>();

    /** Creates a registry backed by {@link Clock#systemUTC()}. */
    public KillSwitchRegistry() {
        this(Clock.systemUTC());
    }

    /** Creates a registry backed by a custom {@link Clock} (useful for deterministic TTL tests). */
    public KillSwitchRegistry(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Trips the kill-switch indefinitely until explicitly reset.
     */
    public KillSwitchState trip(String key, String reason, String actor) {
        return tripInternal(key, reason, actor, null);
    }

    /**
     * Trips the kill-switch for the specified positive TTL duration.
     */
    public KillSwitchState trip(String key, String reason, String actor, Duration ttl) {
        Objects.requireNonNull(ttl, "ttl must not be null");
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive, got: " + ttl);
        }
        return tripInternal(key, reason, actor, ttl);
    }

    private KillSwitchState tripInternal(String key, String reason, String actor, Duration ttl) {
        requireNonBlank(key, "key");
        requireNonBlank(reason, "reason");
        requireNonBlank(actor, "actor");

        Instant now = clock.instant();
        Instant expiresAt = ttl == null ? null : now.plus(ttl);
        KillSwitchState next = new KillSwitchState(key, true, reason, actor, now, expiresAt);
        switches.put(key, next);
        notifyListeners(new KillSwitchEvent(KillSwitchEvent.Type.TRIPPED, next, now));
        return next;
    }

    /**
     * Resets (closes/re-enables) the kill-switch for {@code key}.
     */
    public KillSwitchState reset(String key, String actor) {
        return reset(key, "manual reset", actor);
    }

    /**
     * Resets (closes/re-enables) the kill-switch for {@code key} with an audit reason.
     */
    public KillSwitchState reset(String key, String reason, String actor) {
        requireNonBlank(key, "key");
        requireNonBlank(reason, "reason");
        requireNonBlank(actor, "actor");

        Instant now = clock.instant();
        AtomicReference<KillSwitchEvent> pendingEvent = new AtomicReference<>();

        KillSwitchState updated = switches.compute(key, (k, current) -> {
            if (current != null && current.isExpiredAt(now)) {
                KillSwitchState expiredState = new KillSwitchState(
                        k, false, "TTL expired", "system:ttl", now, null);
                pendingEvent.set(new KillSwitchEvent(KillSwitchEvent.Type.EXPIRED, expiredState, now));
            }
            KillSwitchState resetState = new KillSwitchState(k, false, reason, actor, now, null);
            if (current != null && current.tripped() && !current.isExpiredAt(now)) {
                pendingEvent.set(new KillSwitchEvent(KillSwitchEvent.Type.RESET, resetState, now));
            }
            return resetState;
        });

        KillSwitchEvent event = pendingEvent.get();
        if (event != null) {
            notifyListeners(event);
        }
        return updated;
    }

    /**
     * Returns {@code true} if the kill-switch for {@code key} is currently tripped and not expired.
     */
    public boolean isTripped(String key) {
        requireNonBlank(key, "key");
        return getState(key).map(KillSwitchState::tripped).orElse(false);
    }

    /**
     * Returns the current audit state for {@code key}, lazily expiring TTL-lapsed switches.
     */
    public Optional<KillSwitchState> getState(String key) {
        requireNonBlank(key, "key");
        KillSwitchState current = switches.get(key);
        if (current == null) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        if (!current.isExpiredAt(now)) {
            return Optional.of(current);
        }
        KillSwitchState resolved = expireIfNeeded(key, now);
        return Optional.ofNullable(resolved);
    }

    /**
     * Returns an immutable snapshot of all currently active (tripped and non-expired) switches.
     */
    public Map<String, KillSwitchState> activeSwitches() {
        Instant now = clock.instant();
        Map<String, KillSwitchState> active = new LinkedHashMap<>();
        for (String key : switches.keySet()) {
            KillSwitchState state = expireIfNeeded(key, now);
            if (state != null && state.tripped()) {
                active.put(key, state);
            }
        }
        return Collections.unmodifiableMap(active);
    }

    /**
     * Scans all registered switches and transitions any TTL-lapsed entries to expired.
     *
     * @return number of switches expired by this scan
     */
    public int purgeExpired() {
        Instant now = clock.instant();
        int expiredCount = 0;
        for (Map.Entry<String, KillSwitchState> entry : switches.entrySet()) {
            if (entry.getValue().isExpiredAt(now)) {
                if (expireIfNeededAndReport(entry.getKey(), now)) {
                    expiredCount++;
                }
            }
        }
        return expiredCount;
    }

    /**
     * Registers a listener and returns an {@link AutoCloseable} handle to unsubscribe.
     */
    public AutoCloseable addListener(KillSwitchListener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    /**
     * Removes a previously registered listener.
     */
    public boolean removeListener(KillSwitchListener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        return listeners.remove(listener);
    }

    private KillSwitchState expireIfNeeded(String key, Instant now) {
        AtomicReference<KillSwitchEvent> expiredEvent = new AtomicReference<>();
        KillSwitchState resolved = switches.computeIfPresent(key, (k, current) -> {
            if (current.isExpiredAt(now)) {
                KillSwitchState expired = new KillSwitchState(
                        k, false, "TTL expired", "system:ttl", now, null);
                expiredEvent.set(new KillSwitchEvent(KillSwitchEvent.Type.EXPIRED, expired, now));
                return expired;
            }
            return current;
        });
        KillSwitchEvent event = expiredEvent.get();
        if (event != null) {
            notifyListeners(event);
        }
        return resolved;
    }

    private boolean expireIfNeededAndReport(String key, Instant now) {
        AtomicReference<KillSwitchEvent> expiredEvent = new AtomicReference<>();
        switches.computeIfPresent(key, (k, current) -> {
            if (current.isExpiredAt(now)) {
                KillSwitchState expired = new KillSwitchState(
                        k, false, "TTL expired", "system:ttl", now, null);
                expiredEvent.set(new KillSwitchEvent(KillSwitchEvent.Type.EXPIRED, expired, now));
                return expired;
            }
            return current;
        });
        KillSwitchEvent event = expiredEvent.get();
        if (event != null) {
            notifyListeners(event);
            return true;
        }
        return false;
    }

    private void notifyListeners(KillSwitchEvent event) {
        for (KillSwitchListener listener : listeners) {
            try {
                listener.onEvent(event);
            } catch (RuntimeException ignored) {
                // Isolate listener failures so registry state remains consistent
            }
        }
    }

    private static void requireNonBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
