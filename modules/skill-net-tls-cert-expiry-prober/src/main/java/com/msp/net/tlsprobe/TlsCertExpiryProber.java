package com.msp.net.tlsprobe;

import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure Java 21 TLS certificate chain and expiry D-Day prober.
 *
 * <p>Supports both offline inspection of {@link X509Certificate} chains / {@link SSLSession}s
 * and live TLS socket probing with SNI and configurable {@link SSLSocketFactory}.</p>
 */
public final class TlsCertExpiryProber {

    public static final int DEFAULT_WARNING_THRESHOLD_DAYS = 30;
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(5);

    private TlsCertExpiryProber() {
    }

    /**
     * Probes a remote TLS host on the given port using default timeout (5s) and warning threshold (30 days).
     */
    public static TlsCertProbeResult probe(String host, int port) throws IOException {
        return probe(host, port, DEFAULT_TIMEOUT, DEFAULT_WARNING_THRESHOLD_DAYS);
    }

    /**
     * Probes a remote TLS host using a trust-all inspection {@link SSLSocketFactory}
     * so expired or self-signed certificates can still be inspected.
     */
    public static TlsCertProbeResult probe(
            String host,
            int port,
            Duration timeout,
            int warningThresholdDays
    ) throws IOException {
        return probe(host, port, timeout, warningThresholdDays, createInspectionSocketFactory(), Instant.now());
    }

    /**
     * Probes a TLS endpoint using a caller-supplied {@link SSLSocketFactory}.
     */
    public static TlsCertProbeResult probe(
            String host,
            int port,
            Duration timeout,
            int warningThresholdDays,
            SSLSocketFactory socketFactory
    ) throws IOException {
        return probe(host, port, timeout, warningThresholdDays, socketFactory, Instant.now());
    }

    /**
     * Probes a TLS endpoint with a custom {@link SSLSocketFactory} and deterministic reference time.
     */
    public static TlsCertProbeResult probe(
            String host,
            int port,
            Duration timeout,
            int warningThresholdDays,
            SSLSocketFactory socketFactory,
            Instant referenceTime
    ) throws IOException {
        String normalizedHost = validateHost(host);
        validatePort(port);
        int timeoutMs = validateTimeoutMillis(timeout);
        validateWarningThreshold(warningThresholdDays);
        Objects.requireNonNull(socketFactory, "socketFactory must not be null");
        Objects.requireNonNull(referenceTime, "referenceTime must not be null");

        try (SSLSocket socket = (SSLSocket) socketFactory.createSocket()) {
            socket.setSoTimeout(timeoutMs);
            if (isDnsHostname(normalizedHost)) {
                SSLParameters params = socket.getSSLParameters();
                params.setServerNames(List.of(new SNIHostName(normalizedHost)));
                socket.setSSLParameters(params);
            }
            socket.connect(new InetSocketAddress(normalizedHost, port), timeoutMs);
            socket.startHandshake();
            SSLSession session = socket.getSession();
            return inspectSession(normalizedHost, port, session, referenceTime, warningThresholdDays);
        }
    }

    /**
     * Inspects an established {@link SSLSession} and returns its leaf certificate and full chain report.
     */
    public static TlsCertProbeResult inspectSession(
            String host,
            int port,
            SSLSession session,
            Instant now,
            int warningThresholdDays
    ) throws SSLPeerUnverifiedException {
        String normalizedHost = validateHost(host);
        validatePort(port);
        Objects.requireNonNull(session, "session must not be null");
        Objects.requireNonNull(now, "now must not be null");
        validateWarningThreshold(warningThresholdDays);

        Certificate[] peerCerts = session.getPeerCertificates();
        if (peerCerts == null || peerCerts.length == 0) {
            throw new SSLPeerUnverifiedException("Peer did not present any certificates");
        }
        List<X509Certificate> x509Chain = new ArrayList<>(peerCerts.length);
        for (Certificate cert : peerCerts) {
            if (cert instanceof X509Certificate x509) {
                x509Chain.add(x509);
            }
        }
        if (x509Chain.isEmpty()) {
            throw new SSLPeerUnverifiedException("Peer did not present any X.509 certificates");
        }

        List<CertificateInfo> infos = inspectChain(x509Chain, now, warningThresholdDays);
        String protocol = session.getProtocol() != null ? session.getProtocol() : "UNKNOWN";
        String cipher = session.getCipherSuite() != null ? session.getCipherSuite() : "UNKNOWN";
        return new TlsCertProbeResult(normalizedHost, port, protocol, cipher, now, infos.get(0), infos);
    }

    /**
     * Inspects an array of X.509 certificates forming a chain.
     */
    public static List<CertificateInfo> inspectChain(
            X509Certificate[] chain,
            Instant now,
            int warningThresholdDays
    ) {
        Objects.requireNonNull(chain, "chain must not be null");
        if (chain.length == 0) {
            throw new IllegalArgumentException("chain must not be empty");
        }
        List<X509Certificate> list = new ArrayList<>(chain.length);
        for (X509Certificate cert : chain) {
            if (cert == null) {
                throw new IllegalArgumentException("chain must not contain null certificates");
            }
            list.add(cert);
        }
        return inspectChain(list, now, warningThresholdDays);
    }

    /**
     * Inspects a list of X.509 certificates forming a chain.
     */
    public static List<CertificateInfo> inspectChain(
            List<X509Certificate> chain,
            Instant now,
            int warningThresholdDays
    ) {
        Objects.requireNonNull(chain, "chain must not be null");
        if (chain.isEmpty()) {
            throw new IllegalArgumentException("chain must not be empty");
        }
        Objects.requireNonNull(now, "now must not be null");
        validateWarningThreshold(warningThresholdDays);

        List<CertificateInfo> result = new ArrayList<>(chain.size());
        for (X509Certificate cert : chain) {
            result.add(inspectCertificate(cert, now, warningThresholdDays));
        }
        return List.copyOf(result);
    }

    /**
     * Inspects a single {@link X509Certificate} against the given reference instant and warning threshold.
     */
    public static CertificateInfo inspectCertificate(
            X509Certificate cert,
            Instant now,
            int warningThresholdDays
    ) {
        Objects.requireNonNull(cert, "cert must not be null");
        Objects.requireNonNull(now, "now must not be null");
        validateWarningThreshold(warningThresholdDays);

        String subjectDn = cert.getSubjectX500Principal().getName();
        String issuerDn = cert.getIssuerX500Principal().getName();
        String serialHex = cert.getSerialNumber().toString(16).toUpperCase(Locale.ROOT);
        Instant notBefore = cert.getNotBefore().toInstant();
        Instant notAfter = cert.getNotAfter().toInstant();
        long daysUntilExpiry = ChronoUnit.DAYS.between(now, notAfter);

        ExpiryStatus status;
        if (now.isBefore(notBefore)) {
            status = ExpiryStatus.NOT_YET_VALID;
        } else if (now.isAfter(notAfter)) {
            status = ExpiryStatus.EXPIRED;
        } else if (daysUntilExpiry <= warningThresholdDays) {
            status = ExpiryStatus.EXPIRING_SOON;
        } else {
            status = ExpiryStatus.VALID;
        }

        List<String> sans = extractSans(cert);
        String sigAlg = cert.getSigAlgName() != null ? cert.getSigAlgName() : "UNKNOWN";
        String fingerprint = computeSha256Fingerprint(cert);
        boolean selfSigned = subjectDn.equals(issuerDn);

        return new CertificateInfo(
                subjectDn,
                issuerDn,
                serialHex,
                notBefore,
                notAfter,
                daysUntilExpiry,
                status,
                sans,
                sigAlg,
                fingerprint,
                selfSigned
        );
    }

    private static List<String> extractSans(X509Certificate cert) {
        List<String> sans = new ArrayList<>();
        try {
            Collection<List<?>> altNames = cert.getSubjectAlternativeNames();
            if (altNames == null) {
                return List.of();
            }
            for (List<?> entry : altNames) {
                if (entry == null || entry.size() < 2) {
                    continue;
                }
                Integer type = (entry.get(0) instanceof Integer i) ? i : null;
                Object value = entry.get(1);
                if (type == null || value == null) {
                    continue;
                }
                String prefix = switch (type) {
                    case 1 -> "RFC822:";
                    case 2 -> "DNS:";
                    case 6 -> "URI:";
                    case 7 -> "IP:";
                    default -> "OTHER(" + type + "):";
                };
                sans.add(prefix + value);
            }
        } catch (CertificateParsingException ignored) {
            return List.of();
        }
        return List.copyOf(sans);
    }

    private static String computeSha256Fingerprint(X509Certificate cert) {
        try {
            byte[] encoded = cert.getEncoded();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(encoded);
            StringBuilder sb = new StringBuilder(digest.length * 3 - 1);
            for (int i = 0; i < digest.length; i++) {
                if (i > 0) {
                    sb.append(':');
                }
                sb.append(String.format(Locale.ROOT, "%02X", digest[i] & 0xFF));
            }
            return sb.toString();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to compute SHA-256 certificate fingerprint", e);
        }
    }

    private static SSLSocketFactory createInspectionSocketFactory() {
        try {
            SSLContext ctx = SSLContext.getInstance("TLS");
            TrustManager[] trustAll = new TrustManager[]{
                    new X509TrustManager() {
                        @Override
                        public void checkClientTrusted(X509Certificate[] chain, String authType) {
                        }

                        @Override
                        public void checkServerTrusted(X509Certificate[] chain, String authType) {
                        }

                        @Override
                        public X509Certificate[] getAcceptedIssuers() {
                            return new X509Certificate[0];
                        }
                    }
            };
            ctx.init(null, trustAll, new SecureRandom());
            return ctx.getSocketFactory();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Unable to initialize TLS inspection SSLContext", e);
        }
    }

    private static boolean isDnsHostname(String host) {
        if (host.contains(":")) {
            return false; // IPv6 literal
        }
        // Simple IPv4 literal check
        String[] parts = host.split("\\.", -1);
        if (parts.length == 4) {
            boolean allNumeric = true;
            for (String p : parts) {
                if (p.isEmpty() || !p.chars().allMatch(Character::isDigit)) {
                    allNumeric = false;
                    break;
                }
            }
            if (allNumeric) {
                return false;
            }
        }
        return true;
    }

    private static String validateHost(String host) {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("host must not be null or blank");
        }
        return host.trim();
    }

    private static void validatePort(int port) {
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("port must be between 1 and 65535: " + port);
        }
    }

    private static int validateTimeoutMillis(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout must not be null");
        long ms = timeout.toMillis();
        if (ms <= 0 || ms > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("timeout must be positive: " + timeout);
        }
        return (int) ms;
    }

    private static void validateWarningThreshold(int warningThresholdDays) {
        if (warningThresholdDays < 0) {
            throw new IllegalArgumentException("warningThresholdDays must be >= 0: " + warningThresholdDays);
        }
    }
}
