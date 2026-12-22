package com.msp.ds.rangemap;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Non-overlapping half-open interval map {@code [startInclusive, endExclusive) -> value}
 * supporting overwrite splitting and automatic coalescing of adjacent equal-valued ranges.
 */
public final class NonOverlappingRangeMap<V> {

    public record RangeEntry<V>(long startInclusive, long endExclusive, V value) {}

    private final TreeMap<Long, RangeEntry<V>> map = new TreeMap<>();

    public void put(long startInclusive, long endExclusive, V value) {
        Objects.requireNonNull(value, "value cannot be null");
        if (startInclusive >= endExclusive) {
            throw new IllegalArgumentException("startInclusive must be < endExclusive");
        }
        remove(startInclusive, endExclusive);

        long mergedStart = startInclusive;
        long mergedEnd = endExclusive;

        Map.Entry<Long, RangeEntry<V>> prev = map.lowerEntry(mergedStart);
        if (prev != null && prev.getValue().endExclusive() == mergedStart && prev.getValue().value().equals(value)) {
            mergedStart = prev.getValue().startInclusive();
            map.remove(prev.getKey());
        }
        RangeEntry<V> next = map.get(mergedEnd);
        if (next != null && next.value().equals(value)) {
            mergedEnd = next.endExclusive();
            map.remove(next.startInclusive());
        }
        map.put(mergedStart, new RangeEntry<>(mergedStart, mergedEnd, value));
    }

    public void remove(long startInclusive, long endExclusive) {
        if (startInclusive >= endExclusive) {
            return;
        }
        Map.Entry<Long, RangeEntry<V>> floor = map.floorEntry(startInclusive);
        if (floor != null && floor.getValue().endExclusive() > startInclusive) {
            RangeEntry<V> e = floor.getValue();
            map.remove(e.startInclusive());
            if (e.startInclusive() < startInclusive) {
                map.put(e.startInclusive(), new RangeEntry<>(e.startInclusive(), startInclusive, e.value()));
            }
            if (e.endExclusive() > endExclusive) {
                map.put(endExclusive, new RangeEntry<>(endExclusive, e.endExclusive(), e.value()));
                return;
            }
        }
        List<RangeEntry<V>> overlapping = new ArrayList<>(map.subMap(startInclusive, true, endExclusive, false).values());
        for (RangeEntry<V> e : overlapping) {
            map.remove(e.startInclusive());
            if (e.endExclusive() > endExclusive) {
                map.put(endExclusive, new RangeEntry<>(endExclusive, e.endExclusive(), e.value()));
            }
        }
    }

    public Optional<V> get(long point) {
        Map.Entry<Long, RangeEntry<V>> floor = map.floorEntry(point);
        if (floor != null && point < floor.getValue().endExclusive()) {
            return Optional.of(floor.getValue().value());
        }
        return Optional.empty();
    }

    public List<RangeEntry<V>> entries() {
        return List.copyOf(map.values());
    }
}
