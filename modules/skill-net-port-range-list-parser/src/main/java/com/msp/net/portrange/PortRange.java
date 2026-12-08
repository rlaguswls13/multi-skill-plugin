package com.msp.net.portrange;

/**
 * Immutable inclusive TCP/UDP port range {@code [start, end]} within {@code 1..65535}.
 */
public record PortRange(int start, int end) implements Comparable<PortRange> {

    public static final int MIN_PORT = 1;
    public static final int MAX_PORT = 65_535;

    public PortRange {
        if (start < MIN_PORT || start > MAX_PORT || end < MIN_PORT || end > MAX_PORT) {
            throw new IllegalArgumentException(
                    "Port bounds must be within 1..65535: [" + start + ", " + end + "]");
        }
        if (start > end) {
            throw new IllegalArgumentException(
                    "Start port (" + start + ") must be <= end port (" + end + ")");
        }
    }

    public boolean isSinglePort() {
        return start == end;
    }

    public int size() {
        return end - start + 1;
    }

    public boolean contains(int port) {
        return port >= start && port <= end;
    }

    public String format() {
        return (start == end) ? Integer.toString(start) : (start + "-" + end);
    }

    @Override
    public int compareTo(PortRange other) {
        int cmp = Integer.compare(this.start, other.start);
        return (cmp != 0) ? cmp : Integer.compare(this.end, other.end);
    }

    @Override
    public String toString() {
        return format();
    }
}
