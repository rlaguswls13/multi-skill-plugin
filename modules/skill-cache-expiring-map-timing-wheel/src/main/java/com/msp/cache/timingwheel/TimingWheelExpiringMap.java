package com.msp.cache.timingwheel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Hashed Timing Wheel expiring map providing O(1) insertion and deterministic tick-driven
 * batch expiration without per-key background timers.
 */
public final class TimingWheelExpiringMap<K, V> {

    private static final class Entry<K, V> {
        final K key;
        V value;
        long expireTick;
        int bucket;

        Entry(K key, V value, long expireTick, int bucket) {
            this.key = key;
            this.value = value;
            this.expireTick = expireTick;
            this.bucket = bucket;
        }
    }

    private final int wheelSize;
    private final List<List<Entry<K, V>>> wheel;
    private final Map<K, Entry<K, V>> index = new HashMap<>();
    private long currentTick;

    public TimingWheelExpiringMap(int wheelSize) {
        if (wheelSize <= 0) throw new IllegalArgumentException("wheelSize must be positive");
        this.wheelSize = wheelSize;
        this.wheel = new ArrayList<>(wheelSize);
        for (int i = 0; i < wheelSize; i++) wheel.add(new ArrayList<>());
    }

    public synchronized void put(K key, V value, long ttlTicks) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        if (ttlTicks <= 0) throw new IllegalArgumentException("ttlTicks must be positive");
        remove(key);
        long expireAt = currentTick + ttlTicks;
        int bucket = (int) (expireAt % wheelSize);
        Entry<K, V> entry = new Entry<>(key, value, expireAt, bucket);
        wheel.get(bucket).add(entry);
        index.put(key, entry);
    }

    public synchronized Optional<V> get(K key) {
        Entry<K, V> e = index.get(key);
        if (e == null || e.expireTick <= currentTick) return Optional.empty();
        return Optional.of(e.value);
    }

    public synchronized boolean remove(K key) {
        Entry<K, V> e = index.remove(key);
        if (e == null) return false;
        wheel.get(e.bucket).remove(e);
        return true;
    }

    public synchronized List<K> advanceTicks(long ticks) {
        if (ticks < 0) throw new IllegalArgumentException("ticks must not be negative");
        List<K> expired = new ArrayList<>();
        for (long i = 0; i < ticks; i++) {
            currentTick++;
            int bucket = (int) (currentTick % wheelSize);
            Iterator<Entry<K, V>> it = wheel.get(bucket).iterator();
            while (it.hasNext()) {
                Entry<K, V> e = it.next();
                if (e.expireTick <= currentTick) {
                    it.remove();
                    index.remove(e.key, e);
                    expired.add(e.key);
                }
            }
        }
        return expired;
    }

    public synchronized int size() { return index.size(); }
}
