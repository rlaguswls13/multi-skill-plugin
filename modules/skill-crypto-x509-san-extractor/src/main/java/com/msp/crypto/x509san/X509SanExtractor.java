package com.msp.crypto.x509san;

import javax.security.auth.x500.X500Principal;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 X.509 Subject Alternative Name (SAN) extractor and RFC 6125 wildcard hostname matcher.
 */
public final class X509SanExtractor {

    private X509SanExtractor() {
    }

    /**
     * Extracts DNS, IP, URI, EMAIL SANs and Subject CN fallback from an {@link X509Certificate}.
     */
    public static ExtractedSans extract(X509Certificate certificate) {
        Objects.requireNonNull(certificate, "certificate must not be null");

        List<String> dnsNames = new ArrayList<>();
        List<String> ipAddresses = new ArrayList<>();
        List<String> uris = new ArrayList<>();
        List<String> emails = new ArrayList<>();
        List<SanEntry> allEntries = new ArrayList<>();

        try {
            Collection<List<?>> sans = certificate.getSubjectAlternativeNames();
            if (sans != null) {
                for (List<?> item : sans) {
                    if (item == null || item.size() < 2) {
                        continue;
                    }
                    Integer type = (Integer) item.get(0);
                    Object rawVal = item.get(1);
                    if (!(rawVal instanceof String val) || val.isBlank()) {
                        continue;
                    }
                    switch (type) {
                        case 1 -> {
                            emails.add(val);
                            allEntries.add(new SanEntry(SanType.EMAIL, val));
                        }
                        case 2 -> {
                            dnsNames.add(val);
                            allEntries.add(new SanEntry(SanType.DNS, val));
                        }
                        case 6 -> {
                            uris.add(val);
                            allEntries.add(new SanEntry(SanType.URI, val));
                        }
                        case 7 -> {
                            ipAddresses.add(val);
                            allEntries.add(new SanEntry(SanType.IP, val));
                        }
                        default -> {
                            // Ignore other GeneralName types (otherName, directoryName, etc.)
                        }
                    }
                }
            }
        } catch (CertificateParsingException e) {
            throw new IllegalArgumentException("Failed to parse X.509 Subject Alternative Names", e);
        }

        Optional<String> cn = extractCommonName(certificate.getSubjectX500Principal());
        if (allEntries.isEmpty() && cn.isPresent()) {
            allEntries.add(new SanEntry(SanType.CN_FALLBACK, cn.get()));
        }

        return new ExtractedSans(dnsNames, ipAddresses, uris, emails, cn, allEntries);
    }

    /**
     * Checks whether the given hostname or IP address matches the certificate's SANs
     * (or CN fallback when no DNS/IP SANs are present), following RFC 6125 Section 6.4.3.
     */
    public static boolean matchesHostname(X509Certificate certificate, String hostname) {
        Objects.requireNonNull(certificate, "certificate must not be null");
        if (hostname == null || hostname.isBlank()) {
            return false;
        }
        ExtractedSans sans = extract(certificate);
        String normalizedHost = normalizeHost(hostname);

        if (isIpLiteral(normalizedHost)) {
            for (String ip : sans.ipAddresses()) {
                if (equalsIp(normalizedHost, ip)) {
                    return true;
                }
            }
            return false;
        }

        // Per RFC 6125: if DNS SANs exist, DO NOT fall back to CN
        if (!sans.dnsNames().isEmpty()) {
            for (String pattern : sans.dnsNames()) {
                if (matchesRfc6125Pattern(pattern, normalizedHost)) {
                    return true;
                }
            }
            return false;
        }

        // Only fall back to CN if neither DNS nor IP SANs were present
        if (sans.ipAddresses().isEmpty() && sans.commonName().isPresent()) {
            return matchesRfc6125Pattern(sans.commonName().get(), normalizedHost);
        }
        return false;
    }

    /**
     * Matches a single DNS pattern (e.g. {@code *.example.com} or {@code api.example.com})
     * against a target hostname according to RFC 6125 wildcard rules.
     */
    public static boolean matchesRfc6125Pattern(String pattern, String hostname) {
        if (pattern == null || hostname == null || pattern.isBlank() || hostname.isBlank()) {
            return false;
        }
        String p = normalizeHost(pattern);
        String h = normalizeHost(hostname);
        if (p.isEmpty() || h.isEmpty() || isIpLiteral(h)) {
            return false;
        }
        if (!p.contains("*")) {
            return p.equals(h);
        }
        // Only a single full leftmost wildcard label "*." is allowed
        if (!p.startsWith("*.")) {
            return false;
        }
        String suffix = p.substring(1); // e.g. ".example.com"
        if (suffix.contains("*")) {
            return false;
        }
        // Require at least two labels after "*." (reject "*.com")
        String domainPart = suffix.substring(1);
        String[] domainLabels = domainPart.split("\\.");
        if (domainLabels.length < 2) {
            return false;
        }
        for (String label : domainLabels) {
            if (label.isEmpty()) {
                return false;
            }
        }
        if (!h.endsWith(suffix)) {
            return false;
        }
        String leftLabel = h.substring(0, h.length() - suffix.length());
        return !leftLabel.isEmpty() && !leftLabel.contains(".");
    }

    static Optional<String> extractCommonName(X500Principal principal) {
        if (principal == null) {
            return Optional.empty();
        }
        String rfc2253 = principal.getName(X500Principal.RFC2253);
        if (rfc2253 == null || rfc2253.isBlank()) {
            return Optional.empty();
        }
        for (String rdn : rfc2253.split("(?<!\\\\),")) {
            for (String ava : rdn.split("(?<!\\\\)\\+")) {
                String trimmed = ava.trim();
                if (trimmed.regionMatches(true, 0, "CN=", 0, 3)) {
                    String cn = unescapeRfc2253(trimmed.substring(3).trim());
                    if (!cn.isEmpty()) {
                        return Optional.of(cn);
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static String unescapeRfc2253(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\\' && i + 1 < raw.length()) {
                sb.append(raw.charAt(++i));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String normalizeHost(String host) {
        String s = host.trim().toLowerCase(Locale.ROOT);
        if (s.endsWith(".")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }

    private static boolean isIpLiteral(String value) {
        return value.matches("^[0-9]{1,3}(\\.[0-9]{1,3}){3}$") || value.contains(":");
    }

    private static boolean equalsIp(String a, String b) {
        try {
            return InetAddress.getByName(a).equals(InetAddress.getByName(b));
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
