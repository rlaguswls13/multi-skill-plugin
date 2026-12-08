package com.msp.obs.auditchain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * Thread-safe tamper-evident SHA-256 hash-chained immutable audit log.
 * <p>
 * Each entry's SHA-256 hash is computed over length-prefixed canonical fields
 * ({@code index}, {@code timestamp}, {@code actor}, {@code action}, {@code payload}, {@code previousHash}),
 * preventing delimiter-collision spoofing and enabling exact tamper index detection.
 */
public final class AuditTrailHashChain {

    public static final String GENESIS_HASH = "0".repeat(64);
    private static final HexFormat HEX = HexFormat.of();

    private final List<AuditEntry> entries = new ArrayList<>();

    public synchronized AuditEntry append(String actor, String action, String payload) {
        return append(Instant.now(), actor, action, payload);
    }

    public synchronized AuditEntry append(Instant timestamp, String actor, String action, String payload) {
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        if (actor == null || actor.isBlank()) {
            throw new IllegalArgumentException("actor must not be null or blank");
        }
        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException("action must not be null or blank");
        }
        Objects.requireNonNull(payload, "payload must not be null");

        long index = entries.size();
        String previousHash = entries.isEmpty() ? GENESIS_HASH : entries.get(entries.size() - 1).hash();
        String hash = computeHash(index, timestamp, actor, action, payload, previousHash);

        AuditEntry entry = new AuditEntry(index, timestamp, actor, action, payload, previousHash, hash);
        entries.add(entry);
        return entry;
    }

    public synchronized List<AuditEntry> entries() {
        return List.copyOf(entries);
    }

    public synchronized String headHash() {
        return entries.isEmpty() ? GENESIS_HASH : entries.get(entries.size() - 1).hash();
    }

    public synchronized int size() {
        return entries.size();
    }

    public synchronized ChainVerificationResult verifyChain() {
        return verify(entries);
    }

    /**
     * Verifies an arbitrary list of {@link AuditEntry} records (e.g., loaded from storage or wire).
     */
    public static ChainVerificationResult verify(List<AuditEntry> chain) {
        Objects.requireNonNull(chain, "chain must not be null");
        String expectedPrevHash = GENESIS_HASH;
        for (int i = 0; i < chain.size(); i++) {
            AuditEntry entry = chain.get(i);
            if (entry == null) {
                return ChainVerificationResult.tampered(i, i, "NULL_ENTRY");
            }
            if (entry.index() != i) {
                return ChainVerificationResult.tampered(i, i, "INDEX_MISMATCH");
            }
            if (!expectedPrevHash.equals(entry.previousHash())) {
                return ChainVerificationResult.tampered(i, i, "PREVIOUS_HASH_MISMATCH");
            }
            String expectedHash = computeHash(
                    entry.index(),
                    entry.timestamp(),
                    entry.actor(),
                    entry.action(),
                    entry.payload(),
                    entry.previousHash()
            );
            if (!MessageDigest.isEqual(
                    expectedHash.getBytes(StandardCharsets.US_ASCII),
                    entry.hash().getBytes(StandardCharsets.US_ASCII))) {
                return ChainVerificationResult.tampered(i, i, "HASH_MISMATCH");
            }
            expectedPrevHash = entry.hash();
        }
        return ChainVerificationResult.ok(chain.size());
    }

    public static String computeHash(
            long index,
            Instant timestamp,
            String actor,
            String action,
            String payload,
            String previousHash
    ) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            updateField(md, Long.toString(index));
            updateField(md, timestamp.toString());
            updateField(md, actor);
            updateField(md, action);
            updateField(md, payload);
            updateField(md, previousHash);
            return HEX.formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static void updateField(MessageDigest md, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        byte[] lenPrefix = (bytes.length + ":").getBytes(StandardCharsets.US_ASCII);
        md.update(lenPrefix);
        md.update(bytes);
        md.update((byte) ';');
    }
}
