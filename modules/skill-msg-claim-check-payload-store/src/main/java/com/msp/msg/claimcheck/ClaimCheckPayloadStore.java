package com.msp.msg.claimcheck;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * EIP Claim-Check payload store offloading large payloads and issuing compact tickets with SHA-256 integrity &amp; TTL (Pure Java 21).
 */
public final class ClaimCheckPayloadStore {

    public record ClaimTicket(String claimId, String sha256Hex, int sizeBytes, Instant createdAt, Instant expiresAt) {
    }

    private record StoredPayload(byte[] data, ClaimTicket ticket) {
    }

    private final Duration defaultTtl;
    private final Clock clock;
    private final Map<String, StoredPayload> store = new ConcurrentHashMap<>();

    public ClaimCheckPayloadStore(Duration defaultTtl) {
        this(defaultTtl, Clock.systemUTC());
    }

    public ClaimCheckPayloadStore(Duration defaultTtl, Clock clock) {
        this.defaultTtl = Objects.requireNonNull(defaultTtl, "defaultTtl");
        if (defaultTtl.isNegative() || defaultTtl.isZero()) {
            throw new IllegalArgumentException("defaultTtl must be positive");
        }
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public ClaimTicket checkIn(byte[] payload) {
        return checkIn(payload, defaultTtl);
    }

    public ClaimTicket checkIn(byte[] payload, Duration ttl) {
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(ttl, "ttl");
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
        byte[] copy = Arrays.copyOf(payload, payload.length);
        Instant now = clock.instant();
        String id = "chk-" + UUID.randomUUID();
        ClaimTicket ticket = new ClaimTicket(id, sha256(copy), copy.length, now, now.plus(ttl));
        store.put(id, new StoredPayload(copy, ticket));
        return ticket;
    }

    public ClaimTicket checkInUtf8(String payload) {
        return checkIn(Objects.requireNonNull(payload, "payload").getBytes(StandardCharsets.UTF_8));
    }

    public Optional<byte[]> claim(String claimId) {
        return claimInternal(claimId, false);
    }

    public Optional<byte[]> claimAndDelete(String claimId) {
        return claimInternal(claimId, true);
    }

    public Optional<String> claimUtf8(String claimId) {
        return claim(claimId).map(b -> new String(b, StandardCharsets.UTF_8));
    }

    public boolean verifyIntegrity(ClaimTicket ticket) {
        Objects.requireNonNull(ticket, "ticket");
        return claim(ticket.claimId()).map(bytes -> sha256(bytes).equals(ticket.sha256Hex())).orElse(false);
    }

    public int purgeExpired() {
        Instant now = clock.instant();
        int removed = 0;
        for (Map.Entry<String, StoredPayload> e : store.entrySet()) {
            if (!e.getValue().ticket().expiresAt().isAfter(now)) {
                if (store.remove(e.getKey(), e.getValue())) removed++;
            }
        }
        return removed;
    }

    public int size() {
        purgeExpired();
        return store.size();
    }

    private Optional<byte[]> claimInternal(String claimId, boolean remove) {
        Objects.requireNonNull(claimId, "claimId");
        StoredPayload sp = remove ? store.remove(claimId) : store.get(claimId);
        if (sp == null) return Optional.empty();
        if (!sp.ticket().expiresAt().isAfter(clock.instant())) {
            store.remove(claimId, sp);
            return Optional.empty();
        }
        return Optional.of(Arrays.copyOf(sp.data(), sp.data().length));
    }

    private static String sha256(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
