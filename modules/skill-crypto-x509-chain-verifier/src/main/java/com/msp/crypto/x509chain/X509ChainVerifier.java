package com.msp.crypto.x509chain;

import javax.security.auth.x500.X500Principal;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java 21 X.509 certificate chain orderer and verifier.
 * Validates validity windows (via injectable {@link Clock}), issuer/subject chaining,
 * cryptographic signatures, {@code BasicConstraints (CA:true)} &amp; pathLen,
 * trust anchor termination, and optional leaf hostname/SAN matching.
 */
public final class X509ChainVerifier {

    private final Clock clock;

    public X509ChainVerifier() {
        this(Clock.systemUTC());
    }

    public X509ChainVerifier(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Orders an arbitrary list of X.509 certificates from leaf (end-entity) to top-most issuer.
     */
    public List<X509Certificate> orderChain(List<X509Certificate> certificates) {
        if (certificates == null || certificates.isEmpty()) {
            return List.of();
        }
        if (certificates.size() == 1) {
            return List.copyOf(certificates);
        }

        // Collect all issuers referenced by non-self-signed certificates
        Set<X500Principal> issuersOfOthers = new HashSet<>();
        for (X509Certificate cert : certificates) {
            if (!isSelfSignedDn(cert)) {
                issuersOfOthers.add(cert.getIssuerX500Principal());
            }
        }

        // Leaf is the certificate whose subject is not acting as issuer for another cert
        X509Certificate leaf = null;
        for (X509Certificate cert : certificates) {
            if (!issuersOfOthers.contains(cert.getSubjectX500Principal())) {
                leaf = cert;
                break;
            }
        }
        if (leaf == null) {
            leaf = certificates.get(0);
        }

        List<X509Certificate> remaining = new ArrayList<>(certificates);
        List<X509Certificate> ordered = new ArrayList<>(certificates.size());
        ordered.add(leaf);
        remaining.remove(leaf);

        X509Certificate current = leaf;
        while (!remaining.isEmpty()) {
            if (isSelfSignedDn(current)) {
                break;
            }
            X500Principal neededIssuer = current.getIssuerX500Principal();
            X509Certificate next = null;
            for (X509Certificate candidate : remaining) {
                if (candidate.getSubjectX500Principal().equals(neededIssuer)) {
                    next = candidate;
                    break;
                }
            }
            if (next == null) {
                break;
            }
            ordered.add(next);
            remaining.remove(next);
            current = next;
        }
        // Append any disconnected certificates so callers can inspect the full set
        ordered.addAll(remaining);
        return List.copyOf(ordered);
    }

    /**
     * Verifies a certificate chain without external trust anchors (top certificate must be self-signed).
     */
    public ChainVerificationResult verify(List<X509Certificate> chain) {
        return verify(chain, Set.of(), null);
    }

    /**
     * Verifies a certificate chain against optional trust anchors and an optional expected hostname.
     */
    public ChainVerificationResult verify(
            List<X509Certificate> chain,
            Set<X509Certificate> trustAnchors,
            String expectedHostname) {
        if (chain == null || chain.isEmpty()) {
            return ChainVerificationResult.fail(List.of(), List.of("Certificate chain must not be empty"));
        }

        List<X509Certificate> ordered = orderChain(chain);
        List<String> errors = new ArrayList<>();
        Date now = Date.from(clock.instant());

        // 1. Validity window checks for all certificates in chain
        for (int i = 0; i < ordered.size(); i++) {
            X509Certificate cert = ordered.get(i);
            checkValidity(cert, now, "chain[" + i + "]", errors);
        }

        // 2. Issuer/Subject chaining, signature verification, and BasicConstraints along chain
        for (int i = 0; i < ordered.size() - 1; i++) {
            X509Certificate subjectCert = ordered.get(i);
            X509Certificate issuerCert = ordered.get(i + 1);

            if (!subjectCert.getIssuerX500Principal().equals(issuerCert.getSubjectX500Principal())) {
                errors.add("Chain break between chain[" + i + "] issuer ("
                        + subjectCert.getIssuerX500Principal().getName()
                        + ") and chain[" + (i + 1) + "] subject ("
                        + issuerCert.getSubjectX500Principal().getName() + ")");
                continue;
            }

            checkCaConstraints(issuerCert, i, "chain[" + (i + 1) + "]", errors);
            verifySignature(subjectCert, issuerCert, "chain[" + i + "] signed by chain[" + (i + 1) + "]", errors);
        }

        // 3. Trust anchor / root termination check
        X509Certificate topCert = ordered.get(ordered.size() - 1);
        int intermediatesBelowTop = Math.max(0, ordered.size() - 2);
        if (trustAnchors != null && !trustAnchors.isEmpty()) {
            if (trustAnchors.contains(topCert)) {
                if (ordered.size() > 1) {
                    checkCaConstraints(topCert, intermediatesBelowTop, "trustAnchor", errors);
                }
                if (isSelfSignedDn(topCert)) {
                    verifySignature(topCert, topCert, "trustAnchor self-signature", errors);
                }
            } else {
                X509Certificate matchedAnchor = findIssuerAnchor(topCert, trustAnchors);
                if (matchedAnchor == null) {
                    errors.add("Top certificate is not issued by any provided trust anchor: "
                            + topCert.getSubjectX500Principal().getName());
                } else {
                    checkValidity(matchedAnchor, now, "trustAnchor", errors);
                    checkCaConstraints(matchedAnchor, ordered.size() - 1, "trustAnchor", errors);
                    verifySignature(topCert, matchedAnchor, "topCert signed by trustAnchor", errors);
                }
            }
        } else {
            if (!isSelfSignedDn(topCert)) {
                errors.add("Chain is incomplete: top certificate is not self-signed and no trust anchors were provided");
            } else {
                verifySignature(topCert, topCert, "root self-signature", errors);
            }
        }

        // 4. Optional hostname / SAN matching on leaf certificate
        if (expectedHostname != null && !expectedHostname.isBlank()) {
            X509Certificate leaf = ordered.get(0);
            if (!matchesHostname(leaf, expectedHostname)) {
                errors.add("Leaf certificate does not match expected hostname: " + expectedHostname);
            }
        }

        return errors.isEmpty()
                ? ChainVerificationResult.ok(ordered)
                : ChainVerificationResult.fail(ordered, errors);
    }

    private static void checkValidity(X509Certificate cert, Date now, String label, List<String> errors) {
        try {
            cert.checkValidity(now);
        } catch (CertificateExpiredException e) {
            errors.add(label + " is expired: " + cert.getSubjectX500Principal().getName());
        } catch (CertificateNotYetValidException e) {
            errors.add(label + " is not yet valid: " + cert.getSubjectX500Principal().getName());
        }
    }

    private static void checkCaConstraints(
            X509Certificate issuerCert, int intermediateCAsBelow, String label, List<String> errors) {
        int pathLen = issuerCert.getBasicConstraints();
        if (pathLen < 0) {
            errors.add(label + " is not a CA (BasicConstraints CA:true missing): "
                    + issuerCert.getSubjectX500Principal().getName());
        } else if (intermediateCAsBelow > pathLen) {
            errors.add(label + " pathLenConstraint (" + pathLen
                    + ") exceeded by " + intermediateCAsBelow + " intermediate CA(s)");
        }
    }

    private static void verifySignature(
            X509Certificate cert, X509Certificate issuer, String context, List<String> errors) {
        try {
            cert.verify(issuer.getPublicKey());
        } catch (Exception e) {
            errors.add("Signature verification failed (" + context + "): " + e.getMessage());
        }
    }

    private static X509Certificate findIssuerAnchor(X509Certificate cert, Set<X509Certificate> anchors) {
        for (X509Certificate anchor : anchors) {
            if (cert.getIssuerX500Principal().equals(anchor.getSubjectX500Principal())) {
                return anchor;
            }
        }
        return null;
    }

    private static boolean isSelfSignedDn(X509Certificate cert) {
        return cert.getSubjectX500Principal().equals(cert.getIssuerX500Principal());
    }

    private static boolean matchesHostname(X509Certificate leaf, String hostname) {
        String normalized = normalizeHost(hostname);
        boolean isIp = isIpLiteral(normalized);
        List<String> dnsSans = new ArrayList<>();
        List<String> ipSans = new ArrayList<>();
        try {
            Collection<List<?>> sans = leaf.getSubjectAlternativeNames();
            if (sans != null) {
                for (List<?> entry : sans) {
                    if (entry == null || entry.size() < 2) continue;
                    Integer type = (Integer) entry.get(0);
                    Object val = entry.get(1);
                    if (type == 2 && val instanceof String s) {
                        dnsSans.add(s);
                    } else if (type == 7 && val instanceof String s) {
                        ipSans.add(s);
                    }
                }
            }
        } catch (CertificateParsingException e) {
            return false;
        }

        if (isIp) {
            for (String sanIp : ipSans) {
                if (sameIp(normalized, sanIp)) {
                    return true;
                }
            }
            return false;
        }

        if (!dnsSans.isEmpty()) {
            for (String dns : dnsSans) {
                if (matchesWildcard(dns, normalized)) {
                    return true;
                }
            }
            return false;
        }

        // Fallback to Subject CN when no SAN DNS entries exist
        String cn = extractCn(leaf.getSubjectX500Principal().getName(X500Principal.RFC2253));
        return cn != null && matchesWildcard(cn, normalized);
    }

    private static boolean matchesWildcard(String pattern, String hostname) {
        String p = normalizeHost(pattern);
        if (p.isEmpty() || hostname.isEmpty()) return false;
        if (!p.contains("*")) {
            return p.equals(hostname);
        }
        if (!p.startsWith("*.")) return false;
        String suffix = p.substring(1); // ".example.com"
        if (suffix.contains("*")) return false;
        String[] suffixLabels = suffix.substring(1).split("\\.");
        if (suffixLabels.length < 2) return false; // reject "*.com"
        if (!hostname.endsWith(suffix)) return false;
        String prefix = hostname.substring(0, hostname.length() - suffix.length());
        return !prefix.isEmpty() && !prefix.contains(".");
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

    private static boolean sameIp(String a, String b) {
        try {
            return InetAddress.getByName(a).equals(InetAddress.getByName(b));
        } catch (UnknownHostException e) {
            return false;
        }
    }

    private static String extractCn(String rfc2253Dn) {
        if (rfc2253Dn == null) return null;
        for (String part : rfc2253Dn.split("(?<!\\\\),")) {
            String trimmed = part.trim();
            if (trimmed.regionMatches(true, 0, "CN=", 0, 3)) {
                return trimmed.substring(3).replace("\\,", ",").trim();
            }
        }
        return null;
    }
}
