package com.msp.crypto.ksinspect;

import java.io.ByteArrayInputStream;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 JKS/PKCS12 KeyStore alias, subject DN, and certificate expiration auditor.
 */
public final class KeystoreCertificateInspector {

    public record CertAuditEntry(
            String alias,
            String subjectDn,
            String issuerDn,
            Instant notBefore,
            Instant notAfter,
            long daysRemaining,
            boolean expired,
            boolean expiringSoon) {
    }

    private KeystoreCertificateInspector() {
    }

    public static List<CertAuditEntry> inspect(KeyStore keyStore, Duration warnWindow, Clock clock) {
        Objects.requireNonNull(keyStore, "keyStore must not be null");
        Objects.requireNonNull(warnWindow, "warnWindow must not be null");
        Objects.requireNonNull(clock, "clock must not be null");
        Instant now = clock.instant();
        List<CertAuditEntry> results = new ArrayList<>();
        try {
            Enumeration<String> aliases = keyStore.aliases();
            while (aliases.hasMoreElements()) {
                String alias = aliases.nextElement();
                Certificate cert = keyStore.getCertificate(alias);
                if (cert instanceof X509Certificate x509) {
                    Instant notBefore = x509.getNotBefore().toInstant();
                    Instant notAfter = x509.getNotAfter().toInstant();
                    long daysRemaining = Duration.between(now, notAfter).toDays();
                    boolean expired = now.isAfter(notAfter);
                    boolean expiringSoon = !expired && Duration.between(now, notAfter).compareTo(warnWindow) <= 0;
                    results.add(new CertAuditEntry(
                            alias,
                            x509.getSubjectX500Principal().getName(),
                            x509.getIssuerX500Principal().getName(),
                            notBefore,
                            notAfter,
                            daysRemaining,
                            expired,
                            expiringSoon));
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to inspect KeyStore", e);
        }
        return List.copyOf(results);
    }

    public static List<CertAuditEntry> inspectBytes(
            String type, byte[] keystoreBytes, char[] password, Duration warnWindow, Clock clock) {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(keystoreBytes, "keystoreBytes must not be null");
        try {
            KeyStore ks = KeyStore.getInstance(type);
            ks.load(new ByteArrayInputStream(keystoreBytes), password);
            return inspect(ks, warnWindow, clock);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load " + type + " keystore", e);
        }
    }
}
