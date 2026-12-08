package com.msp.net.sockaddr;

import java.net.InetSocketAddress;
import java.util.Objects;

/**
 * Immutable representation of a validated socket address ({@code host}, {@code port}, {@link HostType}).
 */
public record ParsedSocketAddress(
        String host,
        int port,
        HostType hostType,
        boolean portExplicit
) {
    public ParsedSocketAddress {
        Objects.requireNonNull(host, "host must not be null");
        Objects.requireNonNull(hostType, "hostType must not be null");
        if (host.isEmpty()) {
            throw new IllegalArgumentException("host must not be empty");
        }
        if (port < 1 || port > 65_535) {
            throw new IllegalArgumentException("port must be within 1..65535: " + port);
        }
    }

    /**
     * Formats this socket address in canonical form ({@code [ipv6]:port} or {@code host:port}).
     */
    public String toCanonicalString() {
        return (hostType == HostType.IPV6) ? ("[" + host + "]:" + port) : (host + ":" + port);
    }

    /**
     * Converts this socket address into an unresolved {@link InetSocketAddress} without performing DNS lookup.
     */
    public InetSocketAddress toUnresolvedInetSocketAddress() {
        return InetSocketAddress.createUnresolved(host, port);
    }

    @Override
    public String toString() {
        return toCanonicalString();
    }
}
