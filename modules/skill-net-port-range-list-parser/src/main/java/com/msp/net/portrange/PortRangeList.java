package com.msp.net.portrange;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Immutable, sorted, coalesced collection of {@link PortRange} intervals.
 */
public final class PortRangeList {

    private final List<PortRange> ranges;
    private final int totalPorts;

    PortRangeList(List<PortRange> coalescedRanges) {
        this.ranges = List.copyOf(coalescedRanges);
        int sum = 0;
        for (PortRange r : this.ranges) {
            sum += r.size();
        }
        this.totalPorts = sum;
    }

    /**
     * Returns the immutable sorted list of disjoint, non-adjacent {@link PortRange} intervals.
     */
    public List<PortRange> ranges() {
        return ranges;
    }

    /**
     * Returns the total number of distinct ports covered by this list.
     */
    public int portCount() {
        return totalPorts;
    }

    /**
     * Returns {@code true} if this list contains no ports.
     */
    public boolean isEmpty() {
        return ranges.isEmpty();
    }

    /**
     * Checks in O(log n) time whether the given port is included in this list.
     */
    public boolean contains(int port) {
        if (port < PortRange.MIN_PORT || port > PortRange.MAX_PORT) {
            return false;
        }
        int lo = 0;
        int hi = ranges.size() - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            PortRange cur = ranges.get(mid);
            if (port < cur.start()) {
                hi = mid - 1;
            } else if (port > cur.end()) {
                lo = mid + 1;
            } else {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the canonical comma-separated representation (e.g. {@code "80,443,8000-8080"}).
     */
    public String toCanonicalString() {
        return ranges.stream()
                .map(PortRange::format)
                .collect(Collectors.joining(","));
    }

    /**
     * Expands all ranges into a sorted list of individual port numbers.
     */
    public List<Integer> expandPorts() {
        List<Integer> ports = new ArrayList<>(totalPorts);
        for (PortRange range : ranges) {
            for (int p = range.start(); p <= range.end(); p++) {
                ports.add(p);
            }
        }
        return List.copyOf(ports);
    }

    /**
     * Returns a new coalesced {@link PortRangeList} representing the union of {@code this} and {@code other}.
     */
    public PortRangeList union(PortRangeList other) {
        Objects.requireNonNull(other, "other must not be null");
        List<PortRange> combined = new ArrayList<>(this.ranges.size() + other.ranges.size());
        combined.addAll(this.ranges);
        combined.addAll(other.ranges);
        return coalesce(combined);
    }

    static PortRangeList coalesce(List<PortRange> raw) {
        if (raw.isEmpty()) {
            return new PortRangeList(List.of());
        }
        List<PortRange> sorted = new ArrayList<>(raw);
        Collections.sort(sorted);

        List<PortRange> merged = new ArrayList<>(sorted.size());
        int curStart = sorted.get(0).start();
        int curEnd = sorted.get(0).end();

        for (int i = 1; i < sorted.size(); i++) {
            PortRange next = sorted.get(i);
            if (next.start() <= curEnd + 1) {
                if (next.end() > curEnd) {
                    curEnd = next.end();
                }
            } else {
                merged.add(new PortRange(curStart, curEnd));
                curStart = next.start();
                curEnd = next.end();
            }
        }
        merged.add(new PortRange(curStart, curEnd));
        return new PortRangeList(merged);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PortRangeList other)) {
            return false;
        }
        return this.ranges.equals(other.ranges);
    }

    @Override
    public int hashCode() {
        return ranges.hashCode();
    }

    @Override
    public String toString() {
        return toCanonicalString();
    }
}
