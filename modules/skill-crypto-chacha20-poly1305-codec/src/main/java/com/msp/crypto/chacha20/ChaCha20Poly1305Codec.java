package com.msp.crypto.chacha20;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

/**
 * Pure Java 21 JCE {@code ChaCha20-Poly1305} (RFC 8439) AEAD codec supporting 256-bit keys,
 * 96-bit nonces, optional Additional Authenticated Data (AAD), and Base64 envelope serialization.
 */
public final class ChaCha20Poly1305Codec {

    public static final String TRANSFORMATION = "ChaCha20-Poly1305";
    public static final int KEY_SIZE_BYTES = 32;
    public static final int NONCE_SIZE_BYTES = ChaCha20Envelope.NONCE_SIZE_BYTES;
    public static final int TAG_SIZE_BYTES = ChaCha20Envelope.TAG_SIZE_BYTES;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private ChaCha20Poly1305Codec() {
    }

    public static byte[] generateKey() {
        byte[] key = new byte[KEY_SIZE_BYTES];
        SECURE_RANDOM.nextBytes(key);
        return key;
    }

    public static byte[] generateNonce() {
        byte[] nonce = new byte[NONCE_SIZE_BYTES];
        SECURE_RANDOM.nextBytes(nonce);
        return nonce;
    }

    public static byte[] encrypt(byte[] key, byte[] nonce, byte[] plaintext, byte[] aad)
            throws GeneralSecurityException {
        validateKeyAndNonce(key, nonce);
        if (plaintext == null) {
            throw new IllegalArgumentException("plaintext must not be null");
        }
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "ChaCha20"), new IvParameterSpec(nonce));
        if (aad != null && aad.length > 0) {
            cipher.updateAAD(aad);
        }
        return cipher.doFinal(plaintext);
    }

    public static byte[] decrypt(byte[] key, byte[] nonce, byte[] ciphertextWithTag, byte[] aad)
            throws GeneralSecurityException {
        validateKeyAndNonce(key, nonce);
        if (ciphertextWithTag == null || ciphertextWithTag.length < TAG_SIZE_BYTES) {
            throw new IllegalArgumentException(
                    "ciphertextWithTag must be at least " + TAG_SIZE_BYTES + " bytes");
        }
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "ChaCha20"), new IvParameterSpec(nonce));
        if (aad != null && aad.length > 0) {
            cipher.updateAAD(aad);
        }
        return cipher.doFinal(ciphertextWithTag);
    }

    public static ChaCha20Envelope encryptEnvelope(byte[] key, byte[] plaintext, byte[] aad)
            throws GeneralSecurityException {
        byte[] nonce = generateNonce();
        byte[] ciphertextWithTag = encrypt(key, nonce, plaintext, aad);
        return new ChaCha20Envelope(nonce, ciphertextWithTag);
    }

    public static byte[] decryptEnvelope(byte[] key, ChaCha20Envelope envelope, byte[] aad)
            throws GeneralSecurityException {
        if (envelope == null) {
            throw new IllegalArgumentException("envelope must not be null");
        }
        return decrypt(key, envelope.nonce(), envelope.ciphertextWithTag(), aad);
    }

    public static String encryptToBase64(byte[] key, byte[] plaintext, byte[] aad)
            throws GeneralSecurityException {
        return encryptEnvelope(key, plaintext, aad).toBase64();
    }

    public static byte[] decryptFromBase64(byte[] key, String base64Envelope, byte[] aad)
            throws GeneralSecurityException {
        return decryptEnvelope(key, ChaCha20Envelope.fromBase64(base64Envelope), aad);
    }

    private static void validateKeyAndNonce(byte[] key, byte[] nonce) {
        if (key == null || key.length != KEY_SIZE_BYTES) {
            throw new IllegalArgumentException("key must be exactly " + KEY_SIZE_BYTES + " bytes (256-bit)");
        }
        if (nonce == null || nonce.length != NONCE_SIZE_BYTES) {
            throw new IllegalArgumentException("nonce must be exactly " + NONCE_SIZE_BYTES + " bytes (96-bit)");
        }
    }
}
