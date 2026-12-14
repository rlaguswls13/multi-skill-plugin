package com.msp.prob.stratified;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Maintains independent Algorithm R reservoirs per stratum key so minority categories
 * are guaranteed representation in streaming samples.
 */
public final class StratifiedStreamSampler<K, V> {

    private static final class StratumReservoir<V> {
        final List<V> items;
        long seen;

        StratumReservoir(int cap) {
            this.items = new ArrayList<>(cap);
        }
    }

    private final int perStratumCapacity;
    private final Random random;
    private final Map<K, StratumReservoir<V>> strata = new LinkedHashMap<>();

    public StratifiedStreamSampler(int perStratumCapacity, Random random) {
        if (perStratumCapacity <= 0) throw new IllegalArgumentException("perStratumCapacity must be positive");
        this.perStratumCapacity = perStratumCapacity;
        this.random = Objects.requireNonNull(random, "random");
    }

    public void offer(K stratum, V item) {
        Objects.requireNonNull(stratum, "stratum");
        Objects.requireNonNull(item, "item");
        StratumReservoir<V> res = strata.computeIfAbsent(stratum, k -> new StratumReservoir<>(perStratumCapacity));
        res.seen++;
        if (res.items.size() < perStratumCapacity) {
            res.items.add(item);
        } else {
            long j = Math.floorMod(random.nextLong(), res.seen);
            if (j < perStratumCapacity) {
                res.items.set((int) j, item);
            }
        }
    }

    public Map<K, List<V>> samplesByStratum() {
        Map<K, List<V>> out = new LinkedHashMap<>();
        strata.forEach((k, v) -> out.put(k, List.copyOf(v.items)));
        return out;
    }

    public long seenInStratum(K stratum) {
        StratumReservoir<V> res = strata.get(stratum);
        return res == null ? 0L : res.seen;
    }
}
