package com.msp.crypto.sivtoken;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

/**
 * Deterministic Synthetic-IV (SIV) tokenization engine using HMAC-SHA256 for synthetic IV/tag
 * derivation and AES-CTR for encryption, enabling exact-match lookups on encrypted tokens.
 */
public final class DeterministicSivToken {

    private final byte[] macKey;
    private final byte[] encKey;

    public DeterministicSivToken(byte[] masterKey) {
        Objects.requireNonNull(masterKey, "masterKey cannot be null");
        if (masterKey.length < 32) {
            throw new IllegalArgumentException("masterKey must be at least 32 bytes");
        }
        this.macKey = deriveSubKey(masterKey, "siv-mac-key");
        this.encKey = deriveSubKey(masterKey, "siv-enc-key");
    }

    public String tokenize(String plaintext, String context) {
        Objects.requireNonNull(plaintext, "plaintext cannot be null");
        byte[] ptBytes = plaintext.getBytes(StandardCharsets.UTF_8);
        byte[] ctxBytes = (context == null ? "" : context).getBytes(StandardCharsets.UTF_8);
        byte[] siv = computeSiv(ptBytes, ctxBytes);
        byte[] ct = aesCtr(siv, ptBytes);

        byte[] combined = new byte[16 + ct.length];
        System.arraycopy(siv, 0, combined, 0, 16);
        System.arraycopy(ct, 0, combined, 16, ct.length);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(combined);
    }

    public String detokenize(String token, String context) {
        Objects.requireNonNull(token, "token cannot be null");
        byte[] combined = Base64.getUrlDecoder().decode(token);
        if (combined.length < 16) {
            throw new IllegalArgumentException("Token too short");
        }
        byte[] siv = Arrays.copyOfRange(combined, 0, 16);
        byte[] ct = Arrays.copyOfRange(combined, 16, combined.length);
        byte[] ptBytes = aesCtr(siv, ct);
        byte[] ctxBytes = (context == null ? "" : context).getBytes(StandardCharsets.UTF_8);
        byte[] expectedSiv = computeSiv(ptBytes, ctxBytes);
        if (!MessageDigest.isEqual(siv, expectedSiv)) {
            throw new IllegalArgumentException("Token authentication failed (tampered or wrong context)");
        }
        return new String(ptBytes, StandardCharsets.UTF_8);
    }

    private byte[] computeSiv(byte[] plaintext, byte[] context) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(macKey, "HmacSHA256"));
            mac.update(context);
            mac.update((byte) 0x00);
            mac.update(plaintext);
            return Arrays.copyOf(mac.doFinal(), 16);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", e);
        }
    }

    private byte[] aesCtr(byte[] iv16, byte[] input) {
        try {
            Cipher cipher = Cipher.getInstance("AES/CTR/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(encKey, "AES"), new IvParameterSpec(iv16));
            return cipher.doFinal(input);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES-CTR failed", e);
        }
    }

    private static byte[] deriveSubKey(byte[] master, String label) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(master, "HmacSHA256"));
            return mac.doFinal(label.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Key derivation failed", e);
        }
    }
}
