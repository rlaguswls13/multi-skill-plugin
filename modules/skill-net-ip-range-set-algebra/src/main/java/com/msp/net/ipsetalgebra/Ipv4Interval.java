package com.msp.net.ipsetalgebra;

import java.util.List;

/**
 * Immutable inclusive unsigned 32-bit IPv4 interval {@code [start, end]}.
 */
public record Ipv4Interval(long start, long end) implements Comparable<Ipv4Interval> {

    static final long MAX_IPV4 = 0xFFFFFFFFL;

    public Ipv4Interval {
        if (start < 0L || end > MAX_IPV4 || start > end) {
            throw new IllegalArgumentException("Invalid IPv4 interval: [" + start + ", " + end + "]");
        }
    }

    public String startIp() {
        return Ipv4CidrSetAlgebra.formatIpv4(start);
    }

    public String endIp() {
        return Ipv4CidrSetAlgebra.formatIpv4(end);
    }

    public long size() {
        return end - start + 1L;
    }

    public List<String> toCidrs() {
        return Ipv4CidrSetAlgebra.intervalToCidrs(start, end);
    }

    @Override
    public int compareTo(Ipv4Interval other) {
        int cmp = Long.compare(this.start, other.start);
        return (cmp != 0) ? cmp : Long.compare(this.end, other.end);
    }
}
