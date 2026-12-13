package com.msp.net.tlsprobe;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Result of probing a TLS endpoint or inspecting an {@link javax.net.ssl.SSLSession}.
 */
public record TlsCertProbeResult(
        String host,
        int port,
        String protocol,
        String cipherSuite,
        Instant probedAt,
        CertificateInfo leafCertificate,
        List<CertificateInfo> chain
) {
    public TlsCertProbeResult {
        Objects.requireNonNull(host, "host must not be null");
        Objects.requireNonNull(protocol, "protocol must not be null");
        Objects.requireNonNull(cipherSuite, "cipherSuite must not be null");
        Objects.requireNonNull(probedAt, "probedAt must not be null");
        Objects.requireNonNull(leafCertificate, "leafCertificate must not be null");
        Objects.requireNonNull(chain, "chain must not be null");
        chain = List.copyOf(chain);
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("port must be between 1 and 65535: " + port);
        }
    }

    public long daysUntilExpiry() {
        return leafCertificate.daysUntilExpiry();
    }

    public ExpiryStatus status() {
        return leafCertificate.status();
    }

    public boolean isValid() {
        return leafCertificate.isValid();
    }

    public boolean isExpiringSoon() {
        return leafCertificate.isExpiringSoon();
    }

    public boolean isExpired() {
        return leafCertificate.isExpired();
    }

    public int chainLength() {
        return chain.size();
    }
}
