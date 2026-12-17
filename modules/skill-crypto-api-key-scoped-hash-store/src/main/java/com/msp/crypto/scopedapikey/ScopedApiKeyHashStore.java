package com.msp.crypto.scopedapikey;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure Java SHA-256 hashed scoped API key store.
 * Never persists raw secrets; stores only keyId prefix + SHA-256 hash + scopes/expiry
 * and verifies incoming keys with constant-time digest comparison.
 */
public final class ScopedApiKeyHashStore {

    public record IssuedKey(String keyId, String rawSecretKey, Set<String> scopes, Instant expiresAt) {
        public IssuedKey {
            scopes = Collections.unmodifiableSet(new LinkedHashSet<>(scopes));
        }
    }

    public record KeyRecord(String keyId, byte[] sha256Hash, Set<String> scopes, Instant expiresAt, boolean revoked) {
        public KeyRecord {
            sha256Hash = sha256Hash.clone();
            scopes = Collections.unmodifiableSet(new LinkedHashSet<>(scopes));
        }

        public byte[] sha256Hash() {
            return sha256Hash.clone();
        }
    }

    private final Clock clock;
    private final SecureRandom random;
    private final Map<String, KeyRecord> records = new ConcurrentHashMap<>();

    public ScopedApiKeyHashStore(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.random = new SecureRandom();
    }

    public ScopedApiKeyHashStore() {
        this(Clock.systemUTC());
    }

    public IssuedKey issue(String prefix, Set<String> scopes, Instant expiresAt) {
        if (prefix == null || prefix.isBlank() || prefix.contains(".")) {
            throw new IllegalArgumentException("prefix must be non-blank and not contain '.'");
        }
        Objects.requireNonNull(scopes, "scopes");
        String keyId = prefix + "_" + randomUrlToken(8);
        String secretPart = randomUrlToken(24);
        String rawKey = keyId + "." + secretPart;
        byte[] hash = sha256(rawKey);
        records.put(keyId, new KeyRecord(keyId, hash, scopes, expiresAt, false));
        return new IssuedKey(keyId, rawKey, scopes, expiresAt);
    }

    public Optional<KeyRecord> authenticate(String rawKey, String requiredScope) {
        if (rawKey == null || rawKey.isBlank()) {
            return Optional.empty();
        }
        int dot = rawKey.indexOf('.');
        if (dot <= 0) {
            return Optional.empty();
        }
        String keyId = rawKey.substring(0, dot);
        KeyRecord record = records.get(keyId);
        if (record == null || record.revoked()) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        if (record.expiresAt() != null && !now.isBefore(record.expiresAt())) {
            return Optional.empty();
        }
        byte[] candidateHash = sha256(rawKey);
        if (!MessageDigest.isEqual(record.sha256Hash(), candidateHash)) {
            return Optional.empty();
        }
        if (requiredScope != null && !requiredScope.isBlank() && !record.scopes().contains(requiredScope)) {
            return Optional.empty();
        }
        return Optional.of(record);
    }

    public boolean revoke(String keyId) {
        KeyRecord existing = records.get(keyId);
        if (existing == null) {
            return false;
        }
        records.put(keyId, new KeyRecord(
                existing.keyId(), existing.sha256Hash(), existing.scopes(), existing.expiresAt(), true));
        return true;
    }

    public Map<String, KeyRecord> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(records));
    }

    private String randomUrlToken(int numBytes) {
        byte[] buf = new byte[numBytes];
        random.nextBytes(buf);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
