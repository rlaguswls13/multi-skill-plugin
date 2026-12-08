package com.msp.net.ipv6subnet;

import java.math.BigInteger;
import java.util.Objects;

/**
 * Immutable representation of an IPv6 CIDR block using unsigned 128-bit {@link BigInteger} arithmetic.
 */
public record Ipv6Cidr(
        BigInteger network,
        BigInteger lastAddress,
        int prefixLength
) {
    public Ipv6Cidr {
        Objects.requireNonNull(network, "network must not be null");
        Objects.requireNonNull(lastAddress, "lastAddress must not be null");
        if (prefixLength < 0 || prefixLength > 128) {
            throw new IllegalArgumentException("IPv6 prefix length must be between 0 and 128: " + prefixLength);
        }
        if (network.signum() < 0 || lastAddress.compareTo(Ipv6CidrSubnetter.MAX_IPV6) > 0
                || network.compareTo(lastAddress) > 0) {
            throw new IllegalArgumentException("Invalid IPv6 CIDR bounds");
        }
    }

    /**
     * Returns the RFC 5952 canonical compressed network address.
     */
    public String networkAddress() {
        return Ipv6CidrSubnetter.formatIpv6(network);
    }

    /**
     * Returns the RFC 5952 canonical compressed last address in this CIDR block.
     */
    public String lastAddressString() {
        return Ipv6CidrSubnetter.formatIpv6(lastAddress);
    }

    /**
     * Returns the canonical CIDR string (e.g. {@code "2001:db8::/32"}).
     */
    public String canonicalCidr() {
        return networkAddress() + "/" + prefixLength;
    }

    /**
     * Returns the total number of IPv6 addresses in this CIDR block ({@code 2^(128 - prefixLength)}).
     */
    public BigInteger addressCount() {
        return BigInteger.ONE.shiftLeft(128 - prefixLength);
    }

    /**
     * Checks whether the given IPv6 address string lies within this CIDR block.
     */
    public boolean contains(String ipv6) {
        return contains(Ipv6CidrSubnetter.parseIpv6(ipv6));
    }

    /**
     * Checks whether the given unsigned 128-bit IPv6 address lies within this CIDR block.
     */
    public boolean contains(BigInteger address) {
        Objects.requireNonNull(address, "address must not be null");
        return address.compareTo(network) >= 0 && address.compareTo(lastAddress) <= 0;
    }

    /**
     * Checks whether this CIDR block completely contains {@code other}.
     */
    public boolean contains(Ipv6Cidr other) {
        Objects.requireNonNull(other, "other must not be null");
        return other.network.compareTo(network) >= 0 && other.lastAddress.compareTo(lastAddress) <= 0;
    }

    /**
     * Checks whether this CIDR block overlaps with {@code other}.
     */
    public boolean overlaps(Ipv6Cidr other) {
        Objects.requireNonNull(other, "other must not be null");
        return network.compareTo(other.lastAddress) <= 0 && other.network.compareTo(lastAddress) <= 0;
    }

    @Override
    public String toString() {
        return canonicalCidr();
    }
}
