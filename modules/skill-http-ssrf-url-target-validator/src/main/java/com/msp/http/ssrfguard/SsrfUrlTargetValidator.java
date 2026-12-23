package com.msp.http.ssrfguard;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Validates outbound HTTP(S) target URLs against SSRF attacks by restricting schemes,
 * blocking embedded credentials, and rejecting private/loopback/link-local/cloud-metadata IP ranges.
 */
public final class SsrfUrlTargetValidator {

    public record ValidationResult(boolean safe, String reason) {
        public static ValidationResult ok() { return new ValidationResult(true, "OK"); }
        public static ValidationResult blocked(String reason) { return new ValidationResult(false, reason); }
    }

    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");
    private final Function<String, List<InetAddress>> dnsResolver;

    public SsrfUrlTargetValidator(Function<String, List<InetAddress>> dnsResolver) {
        this.dnsResolver = Objects.requireNonNull(dnsResolver, "dnsResolver must not be null");
    }

    public static SsrfUrlTargetValidator withSystemDns() {
        return new SsrfUrlTargetValidator(host -> {
            try {
                return List.of(InetAddress.getAllByName(host));
            } catch (UnknownHostException e) {
                throw new IllegalArgumentException("Unresolvable host: " + host, e);
            }
        });
    }

    public ValidationResult validate(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return ValidationResult.blocked("Empty URL");
        }
        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException e) {
            return ValidationResult.blocked("Malformed URI");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!ALLOWED_SCHEMES.contains(scheme)) {
            return ValidationResult.blocked("Disallowed scheme: " + scheme);
        }
        if (uri.getUserInfo() != null) {
            return ValidationResult.blocked("URL userinfo is not allowed");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return ValidationResult.blocked("Missing host");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if (lowerHost.equals("localhost") || lowerHost.endsWith(".localhost") || lowerHost.endsWith(".internal")) {
            return ValidationResult.blocked("Internal hostname blocked: " + host);
        }
        List<InetAddress> addresses;
        try {
            addresses = dnsResolver.apply(host);
        } catch (RuntimeException e) {
            return ValidationResult.blocked("DNS resolution failed: " + e.getMessage());
        }
        if (addresses == null || addresses.isEmpty()) {
            return ValidationResult.blocked("No IP addresses resolved");
        }
        for (InetAddress addr : addresses) {
            if (isDisallowedAddress(addr)) {
                return ValidationResult.blocked("Disallowed target IP: " + addr.getHostAddress());
            }
        }
        return ValidationResult.ok();
    }

    public static boolean isDisallowedAddress(InetAddress addr) {
        if (addr.isAnyLocalAddress() || addr.isLoopbackAddress() || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress() || addr.isMulticastAddress()) {
            return true;
        }
        byte[] b = addr.getAddress();
        if (b.length == 4) {
            int b0 = b[0] & 0xFF;
            int b1 = b[1] & 0xFF;
            // 100.64.0.0/10 Carrier-Grade NAT, 169.254.0.0/16 Cloud Metadata
            if (b0 == 100 && (b1 >= 64 && b1 <= 127)) return true;
            if (b0 == 169 && b1 == 254) return true;
            if (b0 == 0) return true;
        } else if (b.length == 16) {
            int b0 = b[0] & 0xFF;
            // fc00::/7 Unique Local Address
            if ((b0 & 0xFE) == 0xFC) return true;
        }
        return false;
    }
}
