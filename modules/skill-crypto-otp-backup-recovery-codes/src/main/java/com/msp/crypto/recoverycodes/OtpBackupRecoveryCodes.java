package com.msp.crypto.recoverycodes;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Single-use 2FA backup recovery code generator, salted SHA-256 hasher, and consumption manager.
 */
public final class OtpBackupRecoveryCodes {

    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    public record StoredCode(String saltBase64, String hashBase64, boolean consumed) {
        public StoredCode markConsumed() {
            return new StoredCode(saltBase64, hashBase64, true);
        }
    }

    public record GeneratedBatch(List<String> plaintextCodes, List<StoredCode> storedCodes) {
    }

    public record ConsumptionResult(boolean matched, List<StoredCode> updatedStore, int remainingCount) {
    }

    private OtpBackupRecoveryCodes() {
    }

    public static GeneratedBatch generateBatch(int count, int groupLength, int groups) {
        if (count <= 0 || groupLength <= 0 || groups <= 0) {
            throw new IllegalArgumentException("count, groupLength, and groups must be positive");
        }
        List<String> plain = new ArrayList<>(count);
        List<StoredCode> stored = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String code = generateSingleCode(groupLength, groups);
            plain.add(code);
            stored.add(hashCode(code));
        }
        return new GeneratedBatch(List.copyOf(plain), List.copyOf(stored));
    }

    public static StoredCode hashCode(String code) {
        String normalized = normalize(code);
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        byte[] digest = sha256(salt, normalized);
        return new StoredCode(
                Base64.getEncoder().encodeToString(salt),
                Base64.getEncoder().encodeToString(digest),
                false
        );
    }

    public static ConsumptionResult verifyAndConsume(String candidateCode, List<StoredCode> store) {
        Objects.requireNonNull(store, "store must not be null");
        if (candidateCode == null || candidateCode.isBlank()) {
            return new ConsumptionResult(false, List.copyOf(store), remainingCount(store));
        }
        String normalized = normalize(candidateCode);
        List<StoredCode> updated = new ArrayList<>(store.size());
        boolean matched = false;
        for (StoredCode entry : store) {
            if (!matched && !entry.consumed()) {
                byte[] salt = Base64.getDecoder().decode(entry.saltBase64());
                byte[] expected = Base64.getDecoder().decode(entry.hashBase64());
                byte[] actual = sha256(salt, normalized);
                if (MessageDigest.isEqual(expected, actual)) {
                    matched = true;
                    updated.add(entry.markConsumed());
                    continue;
                }
            }
            updated.add(entry);
        }
        List<StoredCode> immutable = List.copyOf(updated);
        return new ConsumptionResult(matched, immutable, remainingCount(immutable));
    }

    public static int remainingCount(List<StoredCode> store) {
        int count = 0;
        for (StoredCode c : store) {
            if (!c.consumed()) {
                count++;
            }
        }
        return count;
    }

    private static String generateSingleCode(int groupLength, int groups) {
        StringBuilder sb = new StringBuilder(groups * groupLength + (groups - 1));
        for (int g = 0; g < groups; g++) {
            if (g > 0) {
                sb.append('-');
            }
            for (int i = 0; i < groupLength; i++) {
                sb.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
            }
        }
        return sb.toString();
    }

    private static String normalize(String code) {
        return code.replace("-", "").replace(" ", "").trim().toUpperCase(Locale.ROOT);
    }

    private static byte[] sha256(byte[] salt, String normalizedCode) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(salt);
            md.update(normalizedCode.getBytes(StandardCharsets.UTF_8));
            return md.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
