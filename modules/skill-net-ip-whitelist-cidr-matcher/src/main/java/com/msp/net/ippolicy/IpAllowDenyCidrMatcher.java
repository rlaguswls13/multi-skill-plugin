package com.msp.net.ippolicy;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 prioritized allow/deny IPv4 CIDR policy matcher (DENY overrides ALLOW by default).
 */
public final class IpAllowDenyCidrMatcher {

    public enum Decision { ALLOW, DENY }

    private record Rule(int network, int mask, int prefixLen, Decision decision) {
        boolean matches(int ip) {
            return (ip & mask) == network;
        }
    }

    private final List<Rule> rules = new ArrayList<>();
    private final Decision defaultDecision;

    public IpAllowDenyCidrMatcher(Decision defaultDecision) {
        this.defaultDecision = Objects.requireNonNull(defaultDecision, "defaultDecision must not be null");
    }

    public IpAllowDenyCidrMatcher allow(String cidr) {
        rules.add(parseRule(cidr, Decision.ALLOW));
        return this;
    }

    public IpAllowDenyCidrMatcher deny(String cidr) {
        rules.add(parseRule(cidr, Decision.DENY));
        return this;
    }

    /** Evaluates with deny-overrides-allow semantics across all matching rules. */
    public Decision evaluateDenyOverrides(String ipv4) {
        int ip = parseIpv4(ipv4);
        boolean allowed = false;
        for (Rule r : rules) {
            if (r.matches(ip)) {
                if (r.decision() == Decision.DENY) {
                    return Decision.DENY;
                }
                allowed = true;
            }
        }
        return allowed ? Decision.ALLOW : defaultDecision;
    }

    /** Evaluates using most-specific (longest prefix) matching rule. */
    public Decision evaluateMostSpecific(String ipv4) {
        int ip = parseIpv4(ipv4);
        Rule best = null;
        for (Rule r : rules) {
            if (r.matches(ip) && (best == null || r.prefixLen() > best.prefixLen())) {
                best = r;
            }
        }
        return best != null ? best.decision() : defaultDecision;
    }

    private static Rule parseRule(String cidr, Decision decision) {
        String[] parts = cidr.trim().split("/");
        int ip = parseIpv4(parts[0]);
        int prefix = parts.length == 2 ? Integer.parseInt(parts[1]) : 32;
        if (prefix < 0 || prefix > 32) {
            throw new IllegalArgumentException("Invalid CIDR prefix: " + cidr);
        }
        int mask = prefix == 0 ? 0 : (0xFFFFFFFF << (32 - prefix));
        return new Rule(ip & mask, mask, prefix, decision);
    }

    private static int parseIpv4(String ipv4) {
        String[] octs = Objects.requireNonNull(ipv4, "ipv4 must not be null").trim().split("\\.");
        if (octs.length != 4) {
            throw new IllegalArgumentException("Invalid IPv4: " + ipv4);
        }
        int res = 0;
        for (String o : octs) {
            int v = Integer.parseInt(o);
            if (v < 0 || v > 255) throw new IllegalArgumentException("Invalid octet: " + ipv4);
            res = (res << 8) | v;
        }
        return res;
    }
}
