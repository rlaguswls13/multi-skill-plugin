package com.msp.ds.interner;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Bounded LRU string deduplication pool avoiding JDK global String.intern() Metaspace pressure.
 */
public final class BoundedStringInterner {

    private final int maxEntries;
    private final LinkedHashMap<String, String> pool;
    private long hits = 0;
    private long misses = 0;

    public BoundedStringInterner(int maxEntries) {
        if (maxEntries <= 0) {
            throw new IllegalArgumentException("maxEntries must be > 0");
        }
        this.maxEntries = maxEntries;
        this.pool = new LinkedHashMap<>(Math.min(maxEntries, 16), 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                return size() > BoundedStringInterner.this.maxEntries;
            }
        };
    }

    public synchronized String intern(String value) {
        Objects.requireNonNull(value, "value must not be null");
        String existing = pool.get(value);
        if (existing != null) {
            hits++;
            return existing;
        }
        misses++;
        pool.put(value, value);
        return value;
    }

    public synchronized int size() {
        return pool.size();
    }

    public synchronized long hits() {
        return hits;
    }

    public synchronized long misses() {
        return misses;
    }
}
