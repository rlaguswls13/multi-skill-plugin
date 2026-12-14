package com.msp.msg.partition;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deterministic Kafka-compatible Murmur2 partition key hash assigner with pinned key overrides (Pure Java 21).
 */
public final class PartitionKeyHashAssigner {

    private final int partitionCount;
    private final Map<String, Integer> pinnedKeys = new ConcurrentHashMap<>();

    public PartitionKeyHashAssigner(int partitionCount) {
        if (partitionCount < 1) {
            throw new IllegalArgumentException("partitionCount must be >= 1");
        }
        this.partitionCount = partitionCount;
    }

    public int partitionCount() {
        return partitionCount;
    }

    public void pinKey(String key, int partition) {
        Objects.requireNonNull(key, "key");
        if (partition < 0 || partition >= partitionCount) {
            throw new IllegalArgumentException("partition out of range: " + partition);
        }
        pinnedKeys.put(key, partition);
    }

    public void unpinKey(String key) {
        pinnedKeys.remove(Objects.requireNonNull(key, "key"));
    }

    public int partitionFor(String key) {
        Objects.requireNonNull(key, "key");
        Integer pinned = pinnedKeys.get(key);
        if (pinned != null) return pinned;
        return partitionFor(key.getBytes(StandardCharsets.UTF_8));
    }

    public int partitionFor(byte[] keyBytes) {
        Objects.requireNonNull(keyBytes, "keyBytes");
        int hash = murmur2(keyBytes) & 0x7fffffff;
        return hash % partitionCount;
    }

    public Map<Integer, Long> distribution(Iterable<String> keys) {
        Map<Integer, Long> counts = new LinkedHashMap<>();
        for (int i = 0; i < partitionCount; i++) counts.put(i, 0L);
        for (String k : keys) {
            int p = partitionFor(k);
            counts.merge(p, 1L, Long::sum);
        }
        return counts;
    }

    /** Kafka-compatible Murmur2 32-bit hash (seed = 0x9747b28c). */
    public static int murmur2(byte[] data) {
        int length = data.length;
        int seed = 0x9747b28c;
        int m = 0x5bd1e995;
        int r = 24;
        int h = seed ^ length;
        int length4 = length / 4;
        for (int i = 0; i < length4; i++) {
            int i4 = i * 4;
            int k = (data[i4] & 0xff)
                    + ((data[i4 + 1] & 0xff) << 8)
                    + ((data[i4 + 2] & 0xff) << 16)
                    + ((data[i4 + 3] & 0xff) << 24);
            k *= m;
            k ^= k >>> r;
            k *= m;
            h *= m;
            h ^= k;
        }
        switch (length % 4) {
            case 3: h ^= (data[(length & ~3) + 2] & 0xff) << 16;
            case 2: h ^= (data[(length & ~3) + 1] & 0xff) << 8;
            case 1:
                h ^= data[length & ~3] & 0xff;
                h *= m;
        }
        h ^= h >>> 13;
        h *= m;
        h ^= h >>> 15;
        return h;
    }
}
