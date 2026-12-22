package com.msp.crypto.keyring;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe multi-version symmetric key ring supporting rotation, decrypt-only legacy versions,
 * revocation, and version-tagged AES-GCM encryption/decryption.
 */
public final class KeyVersionRingManager {

    public enum KeyStatus { ACTIVE, DECRYPT_ONLY, REVOKED }

    public record KeyEntry(int version, byte[] keyMaterial, KeyStatus status) {
        public KeyEntry {
            if (version <= 0) {
                throw new IllegalArgumentException("version must be positive");
            }
            Objects.requireNonNull(keyMaterial, "keyMaterial cannot be null");
            if (keyMaterial.length != 16 && keyMaterial.length != 24 && keyMaterial.length != 32) {
                throw new IllegalArgumentException("AES key must be 16, 24, or 32 bytes");
            }
            Objects.requireNonNull(status, "status cannot be null");
            keyMaterial = Arrays.copyOf(keyMaterial, keyMaterial.length);
        }

        @Override
        public byte[] keyMaterial() {
            return Arrays.copyOf(keyMaterial, keyMaterial.length);
        }
    }

    private static final int GCM_IV_LEN = 12;
    private static final int GCM_TAG_BITS = 128;

    private final Map<Integer, KeyEntry> keys = new ConcurrentHashMap<>();
    private final AtomicInteger activeVersion = new AtomicInteger(-1);
    private final SecureRandom random = new SecureRandom();

    public synchronized void registerKey(int version, byte[] keyMaterial, boolean setActive) {
        KeyStatus status = setActive ? KeyStatus.ACTIVE : KeyStatus.DECRYPT_ONLY;
        KeyEntry entry = new KeyEntry(version, keyMaterial, status);
        if (setActive) {
            int prev = activeVersion.get();
            if (prev > 0 && keys.containsKey(prev)) {
                KeyEntry prevEntry = keys.get(prev);
                if (prevEntry.status() == KeyStatus.ACTIVE) {
                    keys.put(prev, new KeyEntry(prev, prevEntry.keyMaterial(), KeyStatus.DECRYPT_ONLY));
                }
            }
            activeVersion.set(version);
        }
        keys.put(version, entry);
    }

    public synchronized int rotate(byte[] newKeyMaterial) {
        int nextVersion = keys.keySet().stream().mapToInt(Integer::intValue).max().orElse(0) + 1;
        registerKey(nextVersion, newKeyMaterial, true);
        return nextVersion;
    }

    public synchronized void revoke(int version) {
        KeyEntry existing = keys.get(version);
        if (existing == null) {
            throw new IllegalArgumentException("Unknown key version: " + version);
        }
        if (activeVersion.get() == version) {
            throw new IllegalStateException("Cannot revoke currently active key version: " + version);
        }
        keys.put(version, new KeyEntry(version, existing.keyMaterial(), KeyStatus.REVOKED));
    }

    public int activeVersion() {
        int v = activeVersion.get();
        if (v <= 0) {
            throw new IllegalStateException("No active key registered");
        }
        return v;
    }

    public KeyStatus statusOf(int version) {
        KeyEntry entry = keys.get(version);
        if (entry == null) {
            throw new IllegalArgumentException("Unknown key version: " + version);
        }
        return entry.status();
    }

    public Set<Integer> versions() {
        return Collections.unmodifiableSet(keys.keySet());
    }

    public String encrypt(byte[] plaintext) {
        Objects.requireNonNull(plaintext, "plaintext cannot be null");
        int ver = activeVersion();
        KeyEntry entry = keys.get(ver);
        byte[] iv = new byte[GCM_IV_LEN];
        random.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(entry.keyMaterial(), "AES"), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] ct = cipher.doFinal(plaintext);
            Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
            return "v" + ver + ":" + enc.encodeToString(iv) + ":" + enc.encodeToString(ct);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encryption failed", e);
        }
    }

    public byte[] decrypt(String token) {
        Objects.requireNonNull(token, "token cannot be null");
        String[] parts = token.split(":");
        if (parts.length != 3 || !parts[0].startsWith("v")) {
            throw new IllegalArgumentException("Invalid versioned ciphertext format");
        }
        int ver = Integer.parseInt(parts[0].substring(1));
        KeyEntry entry = keys.get(ver);
        if (entry == null) {
            throw new IllegalArgumentException("Unknown key version: " + ver);
        }
        if (entry.status() == KeyStatus.REVOKED) {
            throw new IllegalStateException("Key version is revoked: " + ver);
        }
        Base64.Decoder dec = Base64.getUrlDecoder();
        byte[] iv = dec.decode(parts[1]);
        byte[] ct = dec.decode(parts[2]);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(entry.keyMaterial(), "AES"), new GCMParameterSpec(GCM_TAG_BITS, iv));
            return cipher.doFinal(ct);
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Decryption failed", e);
        }
    }

    public String reEncryptIfNeeded(String token) {
        if (token.startsWith("v" + activeVersion() + ":")) {
            return token;
        }
        return encrypt(decrypt(token));
    }

    public static byte[] generateAes256Key() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return key;
    }

    public String encryptUtf8(String plaintext) {
        return encrypt(plaintext.getBytes(StandardCharsets.UTF_8));
    }

    public String decryptUtf8(String token) {
        return new String(decrypt(token), StandardCharsets.UTF_8);
    }
}
