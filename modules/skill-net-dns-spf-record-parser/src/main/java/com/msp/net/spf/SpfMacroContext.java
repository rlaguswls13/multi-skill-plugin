package com.msp.net.spf;

import java.util.Objects;

/**
 * Evaluation context for RFC 7208 §7 SPF macro expansion.
 */
public record SpfMacroContext(
        String sender,
        String localPart,
        String domain,
        String ip,
        String heloDomain,
        String receivingDomain,
        long timestampEpochSeconds
) {
    public SpfMacroContext {
        Objects.requireNonNull(sender, "sender must not be null");
        Objects.requireNonNull(localPart, "localPart must not be null");
        Objects.requireNonNull(domain, "domain must not be null");
        Objects.requireNonNull(ip, "ip must not be null");
        Objects.requireNonNull(heloDomain, "heloDomain must not be null");
        Objects.requireNonNull(receivingDomain, "receivingDomain must not be null");
    }

    /**
     * Convenience factory deriving {@code localPart} and {@code domain} from {@code sender} ({@code local@domain}).
     */
    public static SpfMacroContext of(String sender, String ip, String heloDomain) {
        Objects.requireNonNull(sender, "sender must not be null");
        int at = sender.lastIndexOf('@');
        String local = at > 0 ? sender.substring(0, at) : "postmaster";
        String dom = at >= 0 && at < sender.length() - 1 ? sender.substring(at + 1) : sender;
        return new SpfMacroContext(sender, local, dom, ip, heloDomain, "unknown", 0L);
    }
}
