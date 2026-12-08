package com.msp.net.ipsetalgebra;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 IPv4 CIDR set algebra engine supporting {@code union}, {@code intersection},
 * {@code difference} (subtract), {@code symmetricDifference}, {@code complement},
 * and minimal CIDR coalescing.
 *
 * <p>Accepts CIDR strings ({@code "10.0.0.0/24"}) as well as bare IPv4 addresses
 * ({@code "10.0.0.1"}, treated as {@code /32}). All results are returned as sorted,
 * disjoint, minimal exact CIDR blocks.</p>
 */
public final class Ipv4CidrSetAlgebra {

    private static final long MAX_IPV4 = 0xFFFFFFFFL;

    private Ipv4CidrSetAlgebra() {
    }

    /**
     * Merges overlapping and adjacent IPv4 CIDRs/addresses into the minimal sorted list of exact CIDR blocks.
     */
    public static List<String> coalesce(Collection<String> cidrs) {
        return intervalsToCidrs(toNormalizedIntervals(cidrs));
    }

    /**
     * Computes the set union {@code left ∪ right} as minimal CIDR blocks.
     */
    public static List<String> union(Collection<String> left, Collection<String> right) {
        Objects.requireNonNull(left, "left must not be null");
        Objects.requireNonNull(right, "right must not be null");
        List<Ipv4Interval> combined = new ArrayList<>(left.size() + right.size());
        for (String s : left) {
            combined.add(parseToInterval(s));
        }
        for (String s : right) {
            combined.add(parseToInterval(s));
        }
        return intervalsToCidrs(mergeIntervals(combined));
    }

    /**
     * Computes the set intersection {@code left ∩ right} as minimal CIDR blocks.
     */
    public static List<String> intersection(Collection<String> left, Collection<String> right) {
        List<Ipv4Interval> a = toNormalizedIntervals(left);
        List<Ipv4Interval> b = toNormalizedIntervals(right);
        return intervalsToCidrs(intersectIntervals(a, b));
    }

    /**
     * Computes the set difference {@code minuend \ subtrahend} as minimal CIDR blocks.
     */
    public static List<String> difference(Collection<String> minuend, Collection<String> subtrahend) {
        List<Ipv4Interval> a = toNormalizedIntervals(minuend);
        List<Ipv4Interval> b = toNormalizedIntervals(subtrahend);
        return intervalsToCidrs(subtractIntervals(a, b));
    }

    /**
     * Computes the symmetric difference {@code (left \ right) ∪ (right \ left)} as minimal CIDR blocks.
     */
    public static List<String> symmetricDifference(Collection<String> left, Collection<String> right) {
        List<Ipv4Interval> a = toNormalizedIntervals(left);
        List<Ipv4Interval> b = toNormalizedIntervals(right);
        List<Ipv4Interval> combined = new ArrayList<>();
        combined.addAll(subtractIntervals(a, b));
        combined.addAll(subtractIntervals(b, a));
        return intervalsToCidrs(mergeIntervals(combined));
    }

    /**
     * Computes the complement {@code 0.0.0.0/0 \ cidrs} as minimal CIDR blocks.
     */
    public static List<String> complement(Collection<String> cidrs) {
        List<Ipv4Interval> universe = List.of(new Ipv4Interval(0L, MAX_IPV4));
        List<Ipv4Interval> b = toNormalizedIntervals(cidrs);
        return intervalsToCidrs(subtractIntervals(universe, b));
    }

    /**
     * Returns the exact deduplicated count of IPv4 addresses covered by the given CIDRs.
     */
    public static long totalAddressCount(Collection<String> cidrs) {
        long total = 0L;
        for (Ipv4Interval interval : toNormalizedIntervals(cidrs)) {
            total += interval.size();
        }
        return total;
    }

    /**
     * Checks whether the given IPv4 address is contained in any of the specified CIDRs.
     */
    public static boolean contains(Collection<String> cidrs, String ipv4) {
        long target = parseIpv4(ipv4);
        List<Ipv4Interval> intervals = toNormalizedIntervals(cidrs);
        int lo = 0;
        int hi = intervals.size() - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            Ipv4Interval cur = intervals.get(mid);
            if (target < cur.start()) {
                hi = mid - 1;
            } else if (target > cur.end()) {
                lo = mid + 1;
            } else {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether {@code subset} is completely contained within {@code superset}.
     */
    public static boolean isSubset(Collection<String> subset, Collection<String> superset) {
        return subtractIntervals(toNormalizedIntervals(subset), toNormalizedIntervals(superset)).isEmpty();
    }

    /**
     * Parses a CIDR string or bare IPv4 address into a canonical {@link Ipv4Interval}.
     */
    public static Ipv4Interval parseToInterval(String cidrOrIp) {
        if (cidrOrIp == null || cidrOrIp.isBlank()) {
            throw new IllegalArgumentException("CIDR or IPv4 address must not be null or blank");
        }
        int slashIdx = cidrOrIp.indexOf('/');
        if (slashIdx == -1) {
            long ip = parseIpv4(cidrOrIp);
            return new Ipv4Interval(ip, ip);
        }
        if (slashIdx == 0 || slashIdx != cidrOrIp.lastIndexOf('/') || slashIdx == cidrOrIp.length() - 1) {
            throw new IllegalArgumentException("Invalid IPv4 CIDR format: " + cidrOrIp);
        }
        long ip = parseIpv4(cidrOrIp.substring(0, slashIdx));
        int prefix = parsePrefix(cidrOrIp.substring(slashIdx + 1));
        long mask = (prefix == 0) ? 0L : (~0L << (32 - prefix)) & MAX_IPV4;
        long network = ip & mask;
        long broadcast = network | (~mask & MAX_IPV4);
        return new Ipv4Interval(network, broadcast);
    }

    private static List<Ipv4Interval> toNormalizedIntervals(Collection<String> cidrs) {
        Objects.requireNonNull(cidrs, "cidrs must not be null");
        if (cidrs.isEmpty()) {
            return List.of();
        }
        List<Ipv4Interval> raw = new ArrayList<>(cidrs.size());
        for (String s : cidrs) {
            raw.add(parseToInterval(s));
        }
        return mergeIntervals(raw);
    }

    private static List<Ipv4Interval> mergeIntervals(List<Ipv4Interval> intervals) {
        if (intervals.isEmpty()) {
            return List.of();
        }
        List<Ipv4Interval> sorted = new ArrayList<>(intervals);
        Collections.sort(sorted);

        List<Ipv4Interval> merged = new ArrayList<>(sorted.size());
        long curStart = sorted.get(0).start();
        long curEnd = sorted.get(0).end();

        for (int i = 1; i < sorted.size(); i++) {
            Ipv4Interval next = sorted.get(i);
            if (next.start() <= curEnd + 1L) {
                if (next.end() > curEnd) {
                    curEnd = next.end();
                }
            } else {
                merged.add(new Ipv4Interval(curStart, curEnd));
                curStart = next.start();
                curEnd = next.end();
            }
        }
        merged.add(new Ipv4Interval(curStart, curEnd));
        return merged;
    }

    private static List<Ipv4Interval> intersectIntervals(List<Ipv4Interval> a, List<Ipv4Interval> b) {
        List<Ipv4Interval> result = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < a.size() && j < b.size()) {
            Ipv4Interval ia = a.get(i);
            Ipv4Interval ib = b.get(j);
            long lo = Math.max(ia.start(), ib.start());
            long hi = Math.min(ia.end(), ib.end());
            if (lo <= hi) {
                result.add(new Ipv4Interval(lo, hi));
            }
            if (ia.end() < ib.end()) {
                i++;
            } else {
                j++;
            }
        }
        return result;
    }

    private static List<Ipv4Interval> subtractIntervals(List<Ipv4Interval> minuend, List<Ipv4Interval> subtrahend) {
        if (minuend.isEmpty()) {
            return List.of();
        }
        if (subtrahend.isEmpty()) {
            return minuend;
        }
        List<Ipv4Interval> result = new ArrayList<>();
        int j = 0;
        for (Ipv4Interval m : minuend) {
            long curStart = m.start();
            long curEnd = m.end();

            while (j < subtrahend.size() && subtrahend.get(j).end() < curStart) {
                j++;
            }
            int k = j;
            while (k < subtrahend.size() && subtrahend.get(k).start() <= curEnd) {
                Ipv4Interval s = subtrahend.get(k);
                if (s.start() > curStart) {
                    result.add(new Ipv4Interval(curStart, s.start() - 1L));
                }
                if (s.end() >= curEnd) {
                    curStart = curEnd + 1L;
                    break;
                }
                curStart = s.end() + 1L;
                k++;
            }
            if (curStart <= curEnd) {
                result.add(new Ipv4Interval(curStart, curEnd));
            }
        }
        return result;
    }

    private static List<String> intervalsToCidrs(List<Ipv4Interval> intervals) {
        if (intervals.isEmpty()) {
            return List.of();
        }
        List<String> cidrs = new ArrayList<>();
        for (Ipv4Interval interval : intervals) {
            appendIntervalCidrs(interval.start(), interval.end(), cidrs);
        }
        return List.copyOf(cidrs);
    }

    static List<String> intervalToCidrs(long start, long end) {
        List<String> cidrs = new ArrayList<>();
        appendIntervalCidrs(start, end, cidrs);
        return List.copyOf(cidrs);
    }

    private static void appendIntervalCidrs(long start, long end, List<String> out) {
        long current = start;
        while (current <= end) {
            int maxAlignBits = (current == 0L) ? 32 : Math.min(32, Long.numberOfTrailingZeros(current));
            long remaining = end - current + 1L;
            int maxFitBits = 63 - Long.numberOfLeadingZeros(remaining);
            int blockBits = Math.min(maxAlignBits, maxFitBits);
            int prefixLength = 32 - blockBits;
            out.add(formatIpv4(current) + "/" + prefixLength);
            current += (1L << blockBits);
        }
    }

    static long parseIpv4(String ipv4) {
        if (ipv4 == null || ipv4.isEmpty()) {
            throw new IllegalArgumentException("IPv4 address must not be null or empty");
        }
        String[] parts = ipv4.split("\\.", -1);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Invalid IPv4 address: " + ipv4);
        }
        long result = 0L;
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3 || (part.length() > 1 && part.charAt(0) == '0')) {
                throw new IllegalArgumentException("Invalid IPv4 octet in: " + ipv4);
            }
            int octet = 0;
            for (int i = 0; i < part.length(); i++) {
                char c = part.charAt(i);
                if (c < '0' || c > '9') {
                    throw new IllegalArgumentException("Non-digit in IPv4 address: " + ipv4);
                }
                octet = octet * 10 + (c - '0');
            }
            if (octet > 255) {
                throw new IllegalArgumentException("IPv4 octet out of range: " + ipv4);
            }
            result = (result << 8) | octet;
        }
        return result;
    }

    static String formatIpv4(long unsignedIp) {
        return ((unsignedIp >>> 24) & 0xFF) + "."
                + ((unsignedIp >>> 16) & 0xFF) + "."
                + ((unsignedIp >>> 8) & 0xFF) + "."
                + (unsignedIp & 0xFF);
    }

    private static int parsePrefix(String prefixPart) {
        if (prefixPart.isEmpty() || prefixPart.length() > 2 || (prefixPart.length() > 1 && prefixPart.charAt(0) == '0')) {
            throw new IllegalArgumentException("Invalid IPv4 CIDR prefix: " + prefixPart);
        }
        int prefix = 0;
        for (int i = 0; i < prefixPart.length(); i++) {
            char c = prefixPart.charAt(i);
            if (c < '0' || c > '9') {
                throw new IllegalArgumentException("Invalid IPv4 CIDR prefix: " + prefixPart);
            }
            prefix = prefix * 10 + (c - '0');
        }
        if (prefix < 0 || prefix > 32) {
            throw new IllegalArgumentException("IPv4 CIDR prefix must be between 0 and 32: " + prefix);
        }
        return prefix;
    }
}
