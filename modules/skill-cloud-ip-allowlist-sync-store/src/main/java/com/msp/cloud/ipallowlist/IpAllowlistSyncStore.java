package com.msp.cloud.ipallowlist;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Pure Java 21 lock-free atomic-swap IPv4 CIDR allowlist sync store.
 */
public final class IpAllowlistSyncStore {

    private record CidrRule(int network, int mask) {
        boolean matches(int ip) {
            return (ip & mask) == network;
        }
    }

    private final AtomicReference<List<CidrRule>> rulesRef = new AtomicReference<>(List.of());

    public void sync(List<String> cidrs) {
        Objects.requireNonNull(cidrs, "cidrs must not be null");
        List<CidrRule> parsed = new ArrayList<>(cidrs.size());
        for (String cidr : cidrs) {
            parsed.add(parseCidr(cidr));
        }
        rulesRef.set(List.copyOf(parsed));
    }

    public boolean isAllowed(String ipv4) {
        int ip = parseIpv4(ipv4);
        for (CidrRule rule : rulesRef.get()) {
            if (rule.matches(ip)) {
                return true;
            }
        }
        return false;
    }

    public int ruleCount() {
        return rulesRef.get().size();
    }

    private static CidrRule parseCidr(String cidr) {
        String[] parts = cidr.trim().split("/");
        int ip = parseIpv4(parts[0]);
        int prefix = parts.length == 2 ? Integer.parseInt(parts[1]) : 32;
        if (prefix < 0 || prefix > 32) {
            throw new IllegalArgumentException("Invalid CIDR prefix: " + cidr);
        }
        int mask = prefix == 0 ? 0 : (0xFFFFFFFF << (32 - prefix));
        return new CidrRule(ip & mask, mask);
    }

    private static int parseIpv4(String ipv4) {
        String[] octets = Objects.requireNonNull(ipv4, "ipv4 must not be null").trim().split("\\.");
        if (octets.length != 4) {
            throw new IllegalArgumentException("Invalid IPv4: " + ipv4);
        }
        int res = 0;
        for (String oct : octets) {
            int v = Integer.parseInt(oct);
            if (v < 0 || v > 255) {
                throw new IllegalArgumentException("Invalid IPv4 octet: " + ipv4);
            }
            res = (res << 8) | v;
        }
        return res;
    }
}
