package com.msp.crypto.ed25519;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Objects;

/**
 * Pure Java 21 Ed25519 signature helper (RFC 8032, zero runtime dependencies).
 */
public final class Ed25519SignatureLite {

    private Ed25519SignatureLite() {
    }

    public static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("Ed25519");
            return kpg.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Ed25519 key generation failed", e);
        }
    }

    public static byte[] sign(byte[] message, PrivateKey privateKey) {
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(privateKey, "privateKey");
        try {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initSign(privateKey);
            sig.update(message);
            return sig.sign();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Ed25519 signing failed", e);
        }
    }

    public static String signBase64Url(String message, PrivateKey privateKey) {
        Objects.requireNonNull(message, "message");
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(sign(message.getBytes(StandardCharsets.UTF_8), privateKey));
    }

    public static boolean verify(byte[] message, byte[] signature, PublicKey publicKey) {
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(signature, "signature");
        Objects.requireNonNull(publicKey, "publicKey");
        if (signature.length != 64) {
            return false;
        }
        try {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initVerify(publicKey);
            sig.update(message);
            return sig.verify(signature);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    public static boolean verifyBase64Url(String message, String base64UrlSignature, PublicKey publicKey) {
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(base64UrlSignature, "base64UrlSignature");
        try {
            byte[] sigBytes = Base64.getUrlDecoder().decode(base64UrlSignature);
            return verify(message.getBytes(StandardCharsets.UTF_8), sigBytes, publicKey);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static String encodePublicKeyBase64Url(PublicKey publicKey) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(Objects.requireNonNull(publicKey).getEncoded());
    }

    public static PublicKey decodePublicKeyBase64Url(String base64Url) {
        try {
            byte[] der = Base64.getUrlDecoder().decode(Objects.requireNonNull(base64Url));
            return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid Ed25519 public key", e);
        }
    }

    public static String encodePrivateKeyBase64Url(PrivateKey privateKey) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(Objects.requireNonNull(privateKey).getEncoded());
    }

    public static PrivateKey decodePrivateKeyBase64Url(String base64Url) {
        try {
            byte[] der = Base64.getUrlDecoder().decode(Objects.requireNonNull(base64Url));
            return KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid Ed25519 private key", e);
        }
    }
}
