package com.msp.net.ipv4split;

/**
 * Immutable representation of an inclusive IPv4 address range {@code [startIp, endIp]}.
 */
public record Ipv4Range(
        String startIp,
        String endIp,
        long startUnsigned,
        long endUnsigned
) {
    public Ipv4Range {
        if (startIp == null || endIp == null) {
            throw new IllegalArgumentException("startIp and endIp must not be null");
        }
        if (startUnsigned < 0L || endUnsigned > 0xFFFFFFFFL || startUnsigned > endUnsigned) {
            throw new IllegalArgumentException(
                    "Invalid unsigned IPv4 range: [" + startUnsigned + ", " + endUnsigned + "]");
        }
    }

    /**
     * Returns the total number of IPv4 addresses contained in this range (inclusive).
     */
    public long addressCount() {
        return endUnsigned - startUnsigned + 1L;
    }

    /**
     * Checks whether the given IPv4 address lies within this range (inclusive).
     */
    public boolean contains(String ipv4) {
        long ip = Ipv4RangeSplitter.parseIpv4(ipv4);
        return ip >= startUnsigned && ip <= endUnsigned;
    }
}
