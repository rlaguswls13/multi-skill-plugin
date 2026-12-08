package com.msp.net.ipv6subnet;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 128-bit IPv6 CIDR parser, RFC 5952 canonical formatter,
 * containment checker, and subnet splitter.
 *
 * <p>Performs all parsing and arithmetic offline using {@link BigInteger}
 * without any DNS lookups or third-party dependencies.</p>
 */
public final class Ipv6CidrSubnetter {

    static final BigInteger MAX_IPV6 = BigInteger.ONE.shiftLeft(128).subtract(BigInteger.ONE);

    /**
     * Default safety cap for materialized subnet lists to prevent accidental OOM.
     */
    public static final int MAX_SPLIT_COUNT = 65_536;

    private Ipv6CidrSubnetter() {
    }

    /**
     * Parses an IPv6 CIDR block (e.g. {@code "2001:db8:abcd::1/48"}) into a canonical {@link Ipv6Cidr}
     * with masked network and last addresses.
     */
    public static Ipv6Cidr parseCidr(String cidr) {
        if (cidr == null || cidr.isBlank()) {
            throw new IllegalArgumentException("IPv6 CIDR must not be null or blank");
        }
        int slashIdx = cidr.indexOf('/');
        if (slashIdx <= 0 || slashIdx != cidr.lastIndexOf('/') || slashIdx == cidr.length() - 1) {
            throw new IllegalArgumentException("Invalid IPv6 CIDR format: " + cidr);
        }

        String ipPart = cidr.substring(0, slashIdx);
        String prefixPart = cidr.substring(slashIdx + 1);

        BigInteger ip = parseIpv6(ipPart);
        int prefix = parsePrefix(prefixPart);

        int hostBits = 128 - prefix;
        BigInteger hostMask = BigInteger.ONE.shiftLeft(hostBits).subtract(BigInteger.ONE);
        BigInteger networkMask = MAX_IPV6.xor(hostMask);

        BigInteger network = ip.and(networkMask);
        BigInteger last = network.or(hostMask);
        return new Ipv6Cidr(network, last, prefix);
    }

    /**
     * Checks whether the specified IPv6 address belongs to the given IPv6 CIDR block.
     */
    public static boolean contains(String cidr, String ipv6) {
        return parseCidr(cidr).contains(ipv6);
    }

    /**
     * Splits an IPv6 CIDR block into all equal-sized subnets of {@code newPrefixLength}.
     *
     * <p>To guard against accidental out-of-memory errors, the number of resulting subnets
     * must not exceed {@link #MAX_SPLIT_COUNT} (65,536). For larger splits (e.g. {@code /48}
     * to {@code /64}), use {@link #subnetAt(String, int, BigInteger)} for O(1) random access.</p>
     */
    public static List<Ipv6Cidr> split(String cidr, int newPrefixLength) {
        return split(parseCidr(cidr), newPrefixLength);
    }

    /**
     * Splits an {@link Ipv6Cidr} into all equal-sized subnets of {@code newPrefixLength}.
     */
    public static List<Ipv6Cidr> split(Ipv6Cidr cidr, int newPrefixLength) {
        Objects.requireNonNull(cidr, "cidr must not be null");
        validateSplitPrefix(cidr.prefixLength(), newPrefixLength);

        int shift = newPrefixLength - cidr.prefixLength();
        if (shift > 16) {
            throw new IllegalArgumentException(
                    "Subnet split produces 2^" + shift + " subnets, exceeding safety limit " + MAX_SPLIT_COUNT
                            + "; use subnetAt() for large splits");
        }
        int count = 1 << shift;
        BigInteger step = BigInteger.ONE.shiftLeft(128 - newPrefixLength);
        BigInteger hostMask = step.subtract(BigInteger.ONE);

        List<Ipv6Cidr> result = new ArrayList<>(count);
        BigInteger current = cidr.network();
        for (int i = 0; i < count; i++) {
            result.add(new Ipv6Cidr(current, current.or(hostMask), newPrefixLength));
            current = current.add(step);
        }
        return List.copyOf(result);
    }

    /**
     * Splits an IPv6 CIDR block into canonical CIDR strings (e.g. {@code "/48" -> "/50"}).
     */
    public static List<String> splitToStrings(String cidr, int newPrefixLength) {
        return split(cidr, newPrefixLength).stream()
                .map(Ipv6Cidr::canonicalCidr)
                .toList();
    }

    /**
     * Computes the zero-based {@code index}-th subnet of {@code newPrefixLength} inside {@code cidr}
     * in O(1) time without materializing sibling subnets.
     */
    public static Ipv6Cidr subnetAt(String cidr, int newPrefixLength, BigInteger index) {
        return subnetAt(parseCidr(cidr), newPrefixLength, index);
    }

    /**
     * Computes the zero-based {@code index}-th subnet of {@code newPrefixLength} inside {@code cidr}
     * in O(1) time.
     */
    public static Ipv6Cidr subnetAt(Ipv6Cidr cidr, int newPrefixLength, BigInteger index) {
        Objects.requireNonNull(cidr, "cidr must not be null");
        Objects.requireNonNull(index, "index must not be null");
        validateSplitPrefix(cidr.prefixLength(), newPrefixLength);

        BigInteger totalSubnets = BigInteger.ONE.shiftLeft(newPrefixLength - cidr.prefixLength());
        if (index.signum() < 0 || index.compareTo(totalSubnets) >= 0) {
            throw new IllegalArgumentException(
                    "Subnet index " + index + " out of range [0, " + totalSubnets.subtract(BigInteger.ONE) + "]");
        }

        int hostBits = 128 - newPrefixLength;
        BigInteger step = BigInteger.ONE.shiftLeft(hostBits);
        BigInteger hostMask = step.subtract(BigInteger.ONE);
        BigInteger subnetNet = cidr.network().add(step.multiply(index));
        return new Ipv6Cidr(subnetNet, subnetNet.or(hostMask), newPrefixLength);
    }

    /**
     * Strictly parses an IPv6 address (supporting {@code ::} compression and embedded IPv4)
     * into an unsigned 128-bit {@link BigInteger}.
     */
    public static BigInteger parseIpv6(String ipv6) {
        if (ipv6 == null || ipv6.isEmpty()) {
            throw new IllegalArgumentException("IPv6 address must not be null or empty");
        }
        if (ipv6.indexOf('%') >= 0 || ipv6.indexOf('[') >= 0 || ipv6.indexOf(']') >= 0) {
            throw new IllegalArgumentException("Zone IDs and brackets are not allowed in IPv6 address: " + ipv6);
        }

        int doubleColonIdx = ipv6.indexOf("::");
        if (doubleColonIdx != -1 && ipv6.indexOf("::", doubleColonIdx + 2) != -1) {
            throw new IllegalArgumentException("Multiple '::' compressions in IPv6 address: " + ipv6);
        }

        String leftPart;
        String rightPart;
        boolean hasCompression = doubleColonIdx != -1;
        if (hasCompression) {
            leftPart = ipv6.substring(0, doubleColonIdx);
            rightPart = ipv6.substring(doubleColonIdx + 2);
            if (leftPart.startsWith(":") || leftPart.endsWith(":")
                    || rightPart.startsWith(":") || rightPart.endsWith(":")) {
                throw new IllegalArgumentException("Invalid colon placement in IPv6 address: " + ipv6);
            }
        } else {
            if (ipv6.startsWith(":") || ipv6.endsWith(":")) {
                throw new IllegalArgumentException("Leading or trailing colon in IPv6 address: " + ipv6);
            }
            leftPart = ipv6;
            rightPart = "";
        }

        List<Integer> leftGroups = parseHextetList(leftPart, !hasCompression);
        List<Integer> rightGroups = hasCompression ? parseHextetList(rightPart, true) : List.of();

        int totalGroups = leftGroups.size() + rightGroups.size();
        if (hasCompression) {
            if (totalGroups >= 8) {
                throw new IllegalArgumentException("Too many groups with '::' in IPv6 address: " + ipv6);
            }
        } else {
            if (totalGroups != 8) {
                throw new IllegalArgumentException("IPv6 address must have 8 groups: " + ipv6);
            }
        }

        int zerosToInsert = 8 - totalGroups;
        BigInteger value = BigInteger.ZERO;
        for (int g : leftGroups) {
            value = value.shiftLeft(16).or(BigInteger.valueOf(g));
        }
        if (zerosToInsert > 0) {
            value = value.shiftLeft(16 * zerosToInsert);
        }
        for (int g : rightGroups) {
            value = value.shiftLeft(16).or(BigInteger.valueOf(g));
        }
        return value;
    }

    /**
     * Formats an unsigned 128-bit {@link BigInteger} into RFC 5952 canonical compressed IPv6 form.
     */
    public static String formatIpv6(BigInteger address) {
        int[] groups = toHextets(address);

        int bestStart = -1;
        int bestLen = 0;
        int curStart = -1;
        int curLen = 0;

        for (int i = 0; i < 8; i++) {
            if (groups[i] == 0) {
                if (curStart == -1) {
                    curStart = i;
                    curLen = 1;
                } else {
                    curLen++;
                }
                if (curLen > bestLen) {
                    bestStart = curStart;
                    bestLen = curLen;
                }
            } else {
                curStart = -1;
                curLen = 0;
            }
        }

        // RFC 5952 Section 4.2.2: do not compress a single 16-bit 0 field
        if (bestLen < 2) {
            bestStart = -1;
            bestLen = 0;
        }

        StringBuilder sb = new StringBuilder(39);
        for (int i = 0; i < 8; i++) {
            if (i == bestStart) {
                sb.append("::");
                i += bestLen - 1;
                continue;
            }
            if (i > 0 && !(bestStart != -1 && i == bestStart + bestLen)) {
                sb.append(':');
            }
            sb.append(Integer.toHexString(groups[i]));
        }
        return sb.toString();
    }

    /**
     * Formats an unsigned 128-bit {@link BigInteger} into fully expanded 8x4 lowercase hex groups.
     */
    public static String formatIpv6Expanded(BigInteger address) {
        int[] groups = toHextets(address);
        StringBuilder sb = new StringBuilder(39);
        for (int i = 0; i < 8; i++) {
            if (i > 0) {
                sb.append(':');
            }
            sb.append(String.format("%04x", groups[i]));
        }
        return sb.toString();
    }

    private static int[] toHextets(BigInteger address) {
        Objects.requireNonNull(address, "address must not be null");
        if (address.signum() < 0 || address.compareTo(MAX_IPV6) > 0) {
            throw new IllegalArgumentException("IPv6 value out of 128-bit unsigned range");
        }
        int[] groups = new int[8];
        BigInteger mask = BigInteger.valueOf(0xFFFF);
        for (int i = 7; i >= 0; i--) {
            groups[i] = address.shiftRight((7 - i) * 16).and(mask).intValue();
        }
        return groups;
    }

    private static List<Integer> parseHextetList(String part, boolean allowIpv4Tail) {
        if (part.isEmpty()) {
            return List.of();
        }
        String[] tokens = part.split(":", -1);
        List<Integer> groups = new ArrayList<>(tokens.length + 1);
        for (int i = 0; i < tokens.length; i++) {
            String token = tokens[i];
            if (token.isEmpty()) {
                throw new IllegalArgumentException("Empty group in IPv6 address: " + part);
            }
            if (token.indexOf('.') >= 0) {
                if (!allowIpv4Tail || i != tokens.length - 1) {
                    throw new IllegalArgumentException("Embedded IPv4 must be the final segment: " + part);
                }
                long ipv4 = parseEmbeddedIpv4(token);
                groups.add((int) ((ipv4 >>> 16) & 0xFFFF));
                groups.add((int) (ipv4 & 0xFFFF));
            } else {
                groups.add(parseHextet(token));
            }
        }
        return groups;
    }

    private static int parseHextet(String token) {
        if (token.length() < 1 || token.length() > 4) {
            throw new IllegalArgumentException("Invalid IPv6 hextet length: " + token);
        }
        int value = 0;
        for (int i = 0; i < token.length(); i++) {
            int digit = Character.digit(token.charAt(i), 16);
            if (digit < 0) {
                throw new IllegalArgumentException("Non-hex character in IPv6 hextet: " + token);
            }
            value = (value << 4) | digit;
        }
        return value;
    }

    private static long parseEmbeddedIpv4(String ipv4) {
        String[] parts = ipv4.split("\\.", -1);
        if (parts.length != 4) {
            throw new IllegalArgumentException("Invalid embedded IPv4 address: " + ipv4);
        }
        long result = 0L;
        for (String p : parts) {
            if (p.isEmpty() || p.length() > 3 || (p.length() > 1 && p.charAt(0) == '0')) {
                throw new IllegalArgumentException("Invalid embedded IPv4 octet: " + ipv4);
            }
            int octet = 0;
            for (int i = 0; i < p.length(); i++) {
                char c = p.charAt(i);
                if (c < '0' || c > '9') {
                    throw new IllegalArgumentException("Non-digit in embedded IPv4: " + ipv4);
                }
                octet = octet * 10 + (c - '0');
            }
            if (octet > 255) {
                throw new IllegalArgumentException("Embedded IPv4 octet out of range: " + ipv4);
            }
            result = (result << 8) | octet;
        }
        return result;
    }

    private static int parsePrefix(String prefixPart) {
        if (prefixPart.isEmpty() || prefixPart.length() > 3) {
            throw new IllegalArgumentException("Invalid IPv6 CIDR prefix: " + prefixPart);
        }
        if (prefixPart.length() > 1 && prefixPart.charAt(0) == '0') {
            throw new IllegalArgumentException("Leading zero in IPv6 CIDR prefix: " + prefixPart);
        }
        int prefix = 0;
        for (int i = 0; i < prefixPart.length(); i++) {
            char c = prefixPart.charAt(i);
            if (c < '0' || c > '9') {
                throw new IllegalArgumentException("Invalid IPv6 CIDR prefix: " + prefixPart);
            }
            prefix = prefix * 10 + (c - '0');
        }
        if (prefix < 0 || prefix > 128) {
            throw new IllegalArgumentException("IPv6 CIDR prefix must be between 0 and 128: " + prefix);
        }
        return prefix;
    }

    private static void validateSplitPrefix(int currentPrefix, int newPrefix) {
        if (newPrefix < currentPrefix || newPrefix > 128) {
            throw new IllegalArgumentException(
                    "Target prefix /" + newPrefix + " must be within [/" + currentPrefix + ", /128]");
        }
    }
}
