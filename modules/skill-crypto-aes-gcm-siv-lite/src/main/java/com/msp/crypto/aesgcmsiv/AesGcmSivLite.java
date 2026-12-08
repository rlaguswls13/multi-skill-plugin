package com.msp.crypto.aesgcmsiv;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * Nonce-misuse-resistant deterministic authenticated encryption core (AES-GCM-SIV-Lite).
 * <p>
 * Derives independent MAC and encryption subkeys from the master AES-128/256 key, computes a 96-bit
 * synthetic IV via {@code HMAC-SHA256(macKey, len(nonce)||nonce || len(aad)||aad || len(plaintext)||plaintext)},
 * and seals the plaintext with {@code AES/GCM/NoPadding} binding both nonce and AAD.
 * Identical inputs deterministically yield identical ciphertexts, while nonce reuse across different
 * plaintexts produces distinct synthetic IVs, avoiding catastrophic GCM keystream reuse.
 */
public final class AesGcmSivLite {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final String AES_GCM = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;

    private static final byte[] DOMAIN_SIV_MAC = "aes-gcm-siv-lite:v1:siv-mac".getBytes(StandardCharsets.UTF_8);
    private static final byte[] DOMAIN_AES_ENC = "aes-gcm-siv-lite:v1:aes-enc".getBytes(StandardCharsets.UTF_8);
    private static final byte[] EMPTY = new byte[0];

    private AesGcmSivLite() {
    }

    public static AesGcmSivCiphertext encrypt(byte[] key, byte[] nonce, byte[] plaintext, byte[] aad)
            throws GeneralSecurityException {
        validateKey(key);
        validateNonce(nonce);
        if (plaintext == null) {
            throw new IllegalArgumentException("plaintext must not be null");
        }
        byte[] effectiveAad = aad == null ? EMPTY : aad;

        byte[] macKey = deriveSubkey(key, DOMAIN_SIV_MAC, 32);
        byte[] encKey = deriveSubkey(key, DOMAIN_AES_ENC, key.length);
        try {
            byte[] syntheticIv = deriveSyntheticIv(macKey, nonce, effectiveAad, plaintext);
            byte[] gcmAad = buildGcmAad(nonce, effectiveAad);

            Cipher cipher = Cipher.getInstance(AES_GCM);
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(encKey, "AES"),
                    new GCMParameterSpec(GCM_TAG_BITS, syntheticIv));
            cipher.updateAAD(gcmAad);
            byte[] ciphertextWithTag = cipher.doFinal(plaintext);

            return new AesGcmSivCiphertext(syntheticIv, ciphertextWithTag);
        } finally {
            Arrays.fill(macKey, (byte) 0);
            Arrays.fill(encKey, (byte) 0);
        }
    }

    public static byte[] decrypt(byte[] key, byte[] nonce, AesGcmSivCiphertext sealed, byte[] aad)
            throws GeneralSecurityException {
        validateKey(key);
        validateNonce(nonce);
        if (sealed == null) {
            throw new IllegalArgumentException("sealed ciphertext must not be null");
        }
        byte[] effectiveAad = aad == null ? EMPTY : aad;

        byte[] macKey = deriveSubkey(key, DOMAIN_SIV_MAC, 32);
        byte[] encKey = deriveSubkey(key, DOMAIN_AES_ENC, key.length);
        try {
            byte[] syntheticIv = sealed.syntheticIv();
            byte[] gcmAad = buildGcmAad(nonce, effectiveAad);

            Cipher cipher = Cipher.getInstance(AES_GCM);
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(encKey, "AES"),
                    new GCMParameterSpec(GCM_TAG_BITS, syntheticIv));
            cipher.updateAAD(gcmAad);
            byte[] plaintext = cipher.doFinal(sealed.ciphertextWithTag());

            byte[] expectedSiv = deriveSyntheticIv(macKey, nonce, effectiveAad, plaintext);
            if (!MessageDigest.isEqual(expectedSiv, syntheticIv)) {
                Arrays.fill(plaintext, (byte) 0);
                throw new AEADBadTagException("Synthetic IV verification failed");
            }
            return plaintext;
        } finally {
            Arrays.fill(macKey, (byte) 0);
            Arrays.fill(encKey, (byte) 0);
        }
    }

    public static byte[] encryptToBytes(byte[] key, byte[] nonce, byte[] plaintext, byte[] aad)
            throws GeneralSecurityException {
        return encrypt(key, nonce, plaintext, aad).toBytes();
    }

    public static byte[] decryptFromBytes(byte[] key, byte[] nonce, byte[] combined, byte[] aad)
            throws GeneralSecurityException {
        return decrypt(key, nonce, AesGcmSivCiphertext.fromBytes(combined), aad);
    }

    public static String encryptToBase64(byte[] key, byte[] nonce, byte[] plaintext, byte[] aad)
            throws GeneralSecurityException {
        return encrypt(key, nonce, plaintext, aad).toBase64();
    }

    public static byte[] decryptFromBase64(byte[] key, byte[] nonce, String base64, byte[] aad)
            throws GeneralSecurityException {
        return decrypt(key, nonce, AesGcmSivCiphertext.fromBase64(base64), aad);
    }

    private static byte[] deriveSubkey(byte[] masterKey, byte[] domainLabel, int outLen)
            throws GeneralSecurityException {
        Mac mac = Mac.getInstance(HMAC_SHA256);
        mac.init(new SecretKeySpec(masterKey, HMAC_SHA256));
        byte[] digest = mac.doFinal(domainLabel);
        return Arrays.copyOf(digest, outLen);
    }

    private static byte[] deriveSyntheticIv(byte[] macKey, byte[] nonce, byte[] aad, byte[] plaintext)
            throws GeneralSecurityException {
        Mac mac = Mac.getInstance(HMAC_SHA256);
        mac.init(new SecretKeySpec(macKey, HMAC_SHA256));
        updateLengthPrefixed(mac, nonce);
        updateLengthPrefixed(mac, aad);
        updateLengthPrefixed(mac, plaintext);
        byte[] full = mac.doFinal();
        return Arrays.copyOf(full, AesGcmSivCiphertext.SYNTHETIC_IV_BYTES);
    }

    private static void updateLengthPrefixed(Mac mac, byte[] data) {
        ByteBuffer lenBuf = ByteBuffer.allocate(8).putLong(data.length);
        mac.update(lenBuf.array());
        if (data.length > 0) {
            mac.update(data);
        }
    }

    private static byte[] buildGcmAad(byte[] nonce, byte[] aad) {
        ByteBuffer buf = ByteBuffer.allocate(8 + nonce.length + aad.length);
        buf.putLong(nonce.length);
        buf.put(nonce);
        buf.put(aad);
        return buf.array();
    }

    private static void validateKey(byte[] key) {
        if (key == null || (key.length != 16 && key.length != 32)) {
            throw new IllegalArgumentException("key must be 16 bytes (AES-128) or 32 bytes (AES-256)");
        }
    }

    private static void validateNonce(byte[] nonce) {
        if (nonce == null || nonce.length == 0) {
            throw new IllegalArgumentException("nonce must not be null or empty");
        }
    }
}
