package com.msp.crypto.envelope;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

/**
 * DEK/KEK Envelope Encryption engine generating a fresh random AES-256 DEK per record,
 * encrypting the payload with AES-256-GCM, wrapping the DEK via a pluggable {@link KeyWrappingProvider},
 * and supporting zero-reencryption KEK rotation via {@link #rewrap(EncryptedEnvelope)}.
 */
public final class EnvelopeEncryptionEngine {

    private static final String AES_GCM = "AES/GCM/NoPadding";
    private static final int DEK_SIZE_BYTES = 32;
    private static final int IV_SIZE_BYTES = EncryptedEnvelope.IV_SIZE_BYTES;
    private static final int GCM_TAG_BITS = 128;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final KeyWrappingProvider provider;

    public EnvelopeEncryptionEngine(KeyWrappingProvider provider) {
        if (provider == null) {
            throw new IllegalArgumentException("provider must not be null");
        }
        this.provider = provider;
    }

    public EncryptedEnvelope encrypt(byte[] plaintext, byte[] aad) throws GeneralSecurityException {
        if (plaintext == null) {
            throw new IllegalArgumentException("plaintext must not be null");
        }
        byte[] dek = new byte[DEK_SIZE_BYTES];
        byte[] iv = new byte[IV_SIZE_BYTES];
        SECURE_RANDOM.nextBytes(dek);
        SECURE_RANDOM.nextBytes(iv);

        try {
            Cipher cipher = Cipher.getInstance(AES_GCM);
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(dek, "AES"), new GCMParameterSpec(GCM_TAG_BITS, iv));
            if (aad != null && aad.length > 0) {
                cipher.updateAAD(aad);
            }
            byte[] ciphertextWithTag = cipher.doFinal(plaintext);
            WrappedDek wrapped = provider.wrap(dek);
            return new EncryptedEnvelope(wrapped.keyId(), wrapped.wrappedKey(), iv, ciphertextWithTag);
        } finally {
            Arrays.fill(dek, (byte) 0);
        }
    }

    public byte[] decrypt(EncryptedEnvelope envelope, byte[] aad) throws GeneralSecurityException {
        if (envelope == null) {
            throw new IllegalArgumentException("envelope must not be null");
        }
        byte[] dek = provider.unwrap(new WrappedDek(envelope.keyId(), envelope.wrappedDek()));
        try {
            Cipher cipher = Cipher.getInstance(AES_GCM);
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(dek, "AES"),
                    new GCMParameterSpec(GCM_TAG_BITS, envelope.iv()));
            if (aad != null && aad.length > 0) {
                cipher.updateAAD(aad);
            }
            return cipher.doFinal(envelope.ciphertextWithTag());
        } finally {
            Arrays.fill(dek, (byte) 0);
        }
    }

    /**
     * Re-wraps the DEK under the provider's currently active KEK without re-encrypting the payload ciphertext.
     */
    public EncryptedEnvelope rewrap(EncryptedEnvelope envelope) throws GeneralSecurityException {
        if (envelope == null) {
            throw new IllegalArgumentException("envelope must not be null");
        }
        byte[] dek = provider.unwrap(new WrappedDek(envelope.keyId(), envelope.wrappedDek()));
        try {
            WrappedDek rewrapped = provider.wrap(dek);
            return new EncryptedEnvelope(
                    rewrapped.keyId(),
                    rewrapped.wrappedKey(),
                    envelope.iv(),
                    envelope.ciphertextWithTag());
        } finally {
            Arrays.fill(dek, (byte) 0);
        }
    }

    public boolean needsRewrap(EncryptedEnvelope envelope) {
        if (envelope == null) {
            throw new IllegalArgumentException("envelope must not be null");
        }
        return !provider.activeKeyId().equals(envelope.keyId());
    }
}
