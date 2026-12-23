package com.msp.obs.certwatch;

import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deterministic TLS/X.509 certificate expiration watchlist with injectable Clock.
 */
public final class CertExpirationWatchlist {

    public enum Status {
        OK, WARNING, CRITICAL, EXPIRED
    }

    public record CertStatus(String alias, Instant expiresAt, long daysRemaining, Status status) {
    }

    private final Clock clock;
    private final long warningDays;
    private final long criticalDays;
    private final ConcurrentHashMap<String, Instant> certs = new ConcurrentHashMap<>();

    public CertExpirationWatchlist(Clock clock, long warningDays, long criticalDays) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        if (criticalDays < 0 || warningDays < criticalDays) {
            throw new IllegalArgumentException("Require warningDays >= criticalDays >= 0");
        }
        this.warningDays = warningDays;
        this.criticalDays = criticalDays;
    }

    public void register(String alias, Instant expiresAt) {
        Objects.requireNonNull(alias, "alias must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        certs.put(alias, expiresAt);
    }

    public void register(String alias, X509Certificate certificate) {
        Objects.requireNonNull(certificate, "certificate must not be null");
        register(alias, certificate.getNotAfter().toInstant());
    }

    public List<CertStatus> evaluateAll() {
        Instant now = clock.instant();
        return certs.entrySet().stream()
                .map(e -> evaluate(now, e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(CertStatus::daysRemaining).thenComparing(CertStatus::alias))
                .toList();
    }

    public List<CertStatus> alertsOnly() {
        return evaluateAll().stream().filter(s -> s.status() != Status.OK).toList();
    }

    private CertStatus evaluate(Instant now, String alias, Instant expiresAt) {
        long seconds = Duration.between(now, expiresAt).getSeconds();
        if (seconds <= 0) {
            return new CertStatus(alias, expiresAt, seconds / 86_400L, Status.EXPIRED);
        }
        long days = seconds / 86_400L;
        Status status = days <= criticalDays ? Status.CRITICAL : (days <= warningDays ? Status.WARNING : Status.OK);
        return new CertStatus(alias, expiresAt, days, status);
    }
}
