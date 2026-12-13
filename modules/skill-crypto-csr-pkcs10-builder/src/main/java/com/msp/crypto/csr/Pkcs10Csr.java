package com.msp.crypto.csr;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Immutable PKCS#10 Certificate Signing Request containing DER bytes, PEM text, and metadata.
 */
public record Pkcs10Csr(
        byte[] der,
        String pem,
        String signatureAlgorithm,
        CsrSubject subject,
        List<String> sanDnsNames,
        List<String> sanIpAddresses
) {

    public Pkcs10Csr {
        Objects.requireNonNull(der, "der must not be null");
        Objects.requireNonNull(pem, "pem must not be null");
        Objects.requireNonNull(signatureAlgorithm, "signatureAlgorithm must not be null");
        Objects.requireNonNull(subject, "subject must not be null");
        der = der.clone();
        sanDnsNames = sanDnsNames == null ? List.of() : List.copyOf(sanDnsNames);
        sanIpAddresses = sanIpAddresses == null ? List.of() : List.copyOf(sanIpAddresses);
    }

    @Override
    public byte[] der() {
        return der.clone();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Pkcs10Csr other)) return false;
        return Arrays.equals(der, other.der)
                && pem.equals(other.pem)
                && signatureAlgorithm.equals(other.signatureAlgorithm)
                && subject.equals(other.subject)
                && sanDnsNames.equals(other.sanDnsNames)
                && sanIpAddresses.equals(other.sanIpAddresses);
    }

    @Override
    public int hashCode() {
        return Objects.hash(Arrays.hashCode(der), pem, signatureAlgorithm, subject, sanDnsNames, sanIpAddresses);
    }
}
