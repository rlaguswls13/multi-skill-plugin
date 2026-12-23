package com.msp.net.lpmtrie;

import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 binary bit-trie IPv4 Longest Prefix Match (LPM) routing table.
 */
public final class CidrTrieLpmRouter<V> {

    private static final class Node<V> {
        Node<V> zero;
        Node<V> one;
        V value;
        boolean hasValue;
    }

    private final Node<V> root = new Node<>();

    public void addRoute(String cidr, V nextHop) {
        Objects.requireNonNull(cidr, "cidr must not be null");
        Objects.requireNonNull(nextHop, "nextHop must not be null");
        String[] parts = cidr.trim().split("/");
        int ip = parseIpv4(parts[0]);
        int prefix = parts.length == 2 ? Integer.parseInt(parts[1]) : 32;
        if (prefix < 0 || prefix > 32) {
            throw new IllegalArgumentException("Invalid CIDR prefix: " + cidr);
        }
        Node<V> curr = root;
        for (int i = 0; i < prefix; i++) {
            int bit = (ip >>> (31 - i)) & 1;
            if (bit == 0) {
                if (curr.zero == null) curr.zero = new Node<>();
                curr = curr.zero;
            } else {
                if (curr.one == null) curr.one = new Node<>();
                curr = curr.one;
            }
        }
        curr.value = nextHop;
        curr.hasValue = true;
    }

    public Optional<V> lookup(String ipv4) {
        int ip = parseIpv4(ipv4);
        Node<V> curr = root;
        V best = curr.hasValue ? curr.value : null;
        for (int i = 0; i < 32 && curr != null; i++) {
            int bit = (ip >>> (31 - i)) & 1;
            curr = (bit == 0) ? curr.zero : curr.one;
            if (curr != null && curr.hasValue) {
                best = curr.value;
            }
        }
        return Optional.ofNullable(best);
    }

    static int parseIpv4(String ipv4) {
        String[] octs = Objects.requireNonNull(ipv4, "ipv4 must not be null").trim().split("\\.");
        if (octs.length != 4) {
            throw new IllegalArgumentException("Invalid IPv4: " + ipv4);
        }
        int res = 0;
        for (String oct : octs) {
            int v = Integer.parseInt(oct);
            if (v < 0 || v > 255) {
                throw new IllegalArgumentException("Invalid IPv4 octet: " + ipv4);
            }
            res = (res << 8) | v;
        }
        return res;
    }
}
