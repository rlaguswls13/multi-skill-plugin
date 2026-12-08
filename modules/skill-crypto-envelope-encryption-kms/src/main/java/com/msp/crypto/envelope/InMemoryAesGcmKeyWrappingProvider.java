package com.msp.crypto.envelope;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Zero-dependency in-memory AES-256-GCM {@link KeyWrappingProvider} supporting multi-version KEKs
 * and seamless active key rotation.
 */
public final class InMemoryAesGcmKeyWrappingProvider implements KeyWrappingProvider {

    private static final String AES_GCM = "AES/GCM/NoPadding";
    private static final int KEK_SIZE_BYTES = 32;
    private static final int IV_SIZE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final Map<String, byte[]> keys = new ConcurrentHashMap<>();
    private volatile String activeKeyId;

    public InMemoryAesGcmKeyWrappingProvider(String initialKeyId, byte[] initialKek) {
        registerKey(initialKeyId, initialKek, true);
    }

    public static byte[] generateKek() {
        byte[] kek = new byte[KEK_SIZE_BYTES];
        SECURE_RANDOM.nextBytes(kek);
        return kek;
    }

    public void registerKey(String keyId, byte[] kek, boolean makeActive) {
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalArgumentException("keyId must not be null or blank");
        }
        if (kek == null || kek.length != KEK_SIZE_BYTES) {
            throw new IllegalArgumentException("KEK must be exactly " + KEK_SIZE_BYTES + " bytes (AES-256)");
        }
        keys.put(keyId, Arrays.copyOf(kek, kek.length));
        if (makeActive) {
            this.activeKeyId = keyId;
        }
    }

    public void rotateActiveKey(String newKeyId, byte[] newKek) {
        registerKey(newKeyId, newKek, true);
    }

    @Override
    public String activeKeyId() {
        return activeKeyId;
    }

    @Override
    public WrappedDek wrap(byte[] plaintextDek) throws GeneralSecurityException {
        if (plaintextDek == null || plaintextDek.length == 0) {
            throw new IllegalArgumentException("plaintextDek must not be null or empty");
        }
        String keyId = this.activeKeyId;
        byte[] kek = keys.get(keyId);
        if (kek == null) {
            throw new KeyException("Active KEK not found: " + keyId);
        }
        byte[] iv = new byte[IV_SIZE_BYTES];
        SECURE_RANDOM.nextBytes(iv);

        Cipher cipher = Cipher.getInstance(AES_GCM);
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(kek, "AES"), new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(keyId.getBytes(StandardCharsets.UTF_8));
        byte[] ct = cipher.doFinal(plaintextDek);

        byte[] wrapped = new byte[IV_SIZE_BYTES + ct.length];
        System.arraycopy(iv, 0, wrapped, 0, IV_SIZE_BYTES);
        System.arraycopy(ct, 0, wrapped, IV_SIZE_BYTES, ct.length);
        return new WrappedDek(keyId, wrapped);
    }

    @Override
    public byte[] unwrap(WrappedDek wrappedDek) throws GeneralSecurityException {
        if (wrappedDek == null) {
            throw new IllegalArgumentException("wrappedDek must not be null");
        }
        byte[] kek = keys.get(wrappedDek.keyId());
        if (kek == null) {
            throw new KeyException("Unknown KEK keyId: " + wrappedDek.keyId());
        }
        byte[] wrapped = wrappedDek.wrappedKey();
        if (wrapped.length < IV_SIZE_BYTES + 16) {
            throw new IllegalArgumentException("Wrapped DEK payload is truncated");
        }
        byte[] iv = Arrays.copyOfRange(wrapped, 0, IV_SIZE_BYTES);
        byte[] ct = Arrays.copyOfRange(wrapped, IV_SIZE_BYTES, wrapped.length);

        Cipher cipher = Cipher.getInstance(AES_GCM);
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(kek, "AES"), new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(wrappedDek.keyId().getBytes(StandardCharsets.UTF_8));
        return cipher.doFinal(ct);
    }
}
