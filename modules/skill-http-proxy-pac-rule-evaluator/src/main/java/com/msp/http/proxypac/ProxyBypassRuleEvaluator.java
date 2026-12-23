package com.msp.http.proxypac;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Evaluates {@code NO_PROXY} / PAC bypass rules supporting exact hosts, domain suffixes
 * ({@code .corp.local}), wildcards ({@code *.internal}), optional ports, and IPv4 CIDR blocks.
 */
public final class ProxyBypassRuleEvaluator {

    private final List<String> rules;

    public ProxyBypassRuleEvaluator(String noProxyCsv) {
        List<String> parsed = new ArrayList<>();
        if (noProxyCsv != null) {
            for (String token : noProxyCsv.split(",")) {
                String t = token.trim().toLowerCase(Locale.ROOT);
                if (!t.isEmpty()) parsed.add(t);
            }
        }
        this.rules = List.copyOf(parsed);
    }

    public boolean shouldBypass(String host, int port) {
        if (host == null || host.isBlank()) return false;
        String h = host.trim().toLowerCase(Locale.ROOT);
        for (String rule : rules) {
            if ("*".equals(rule)) return true;
            if (rule.contains("/") && matchesIpv4Cidr(h, rule)) {
                return true;
            }
            String ruleHost = rule;
            int rulePort = -1;
            int colon = rule.lastIndexOf(':');
            if (colon > 0 && rule.indexOf(':') == colon) {
                try {
                    rulePort = Integer.parseInt(rule.substring(colon + 1));
                    ruleHost = rule.substring(0, colon);
                } catch (NumberFormatException ignored) {
                }
            }
            if (rulePort != -1 && rulePort != port) {
                continue;
            }
            if (ruleHost.startsWith("*.")) {
                String suffix = ruleHost.substring(1); // .domain
                if (h.endsWith(suffix)) return true;
            } else if (ruleHost.startsWith(".")) {
                if (h.endsWith(ruleHost) || h.equals(ruleHost.substring(1))) return true;
            } else if (h.equals(ruleHost) || h.endsWith("." + ruleHost)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesIpv4Cidr(String ipStr, String cidr) {
        String[] parts = cidr.split("/");
        if (parts.length != 2) return false;
        Long ip = parseIpv4(ipStr);
        Long net = parseIpv4(parts[0]);
        if (ip == null || net == null) return false;
        int prefix;
        try {
            prefix = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return false;
        }
        if (prefix < 0 || prefix > 32) return false;
        long mask = prefix == 0 ? 0L : (0xFFFFFFFFL << (32 - prefix)) & 0xFFFFFFFFL;
        return (ip & mask) == (net & mask);
    }

    private static Long parseIpv4(String s) {
        String[] octets = s.split("\\.");
        if (octets.length != 4) return null;
        long result = 0L;
        for (String o : octets) {
            try {
                int v = Integer.parseInt(o);
                if (v < 0 || v > 255) return null;
                result = (result << 8) | v;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return result;
    }
}
