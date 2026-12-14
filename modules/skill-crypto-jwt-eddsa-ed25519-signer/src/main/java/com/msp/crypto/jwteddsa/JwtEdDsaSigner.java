package com.msp.crypto.jwteddsa;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Base64;
import java.util.Objects;

/**
 * Pure Java 21 RFC 8037 EdDSA (Ed25519) JWT signer and verifier.
 */
public final class JwtEdDsaSigner {

    public record VerifiedEdJwt(String headerJson, String payloadJson) {}

    private static final Base64.Encoder B64_ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_DEC = Base64.getUrlDecoder();

    private JwtEdDsaSigner() {}

    public static KeyPair generateKeyPair() {
        try {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Ed25519 KeyPairGenerator unavailable", e);
        }
    }

    public static String sign(String payloadJson, PrivateKey privateKey) {
        return sign(payloadJson, null, privateKey);
    }

    public static String sign(String payloadJson, String kid, PrivateKey privateKey) {
        Objects.requireNonNull(payloadJson, "payloadJson");
        Objects.requireNonNull(privateKey, "privateKey");
        String headerJson = (kid == null || kid.isBlank())
                ? "{\"alg\":\"EdDSA\",\"typ\":\"JWT\"}"
                : "{\"alg\":\"EdDSA\",\"typ\":\"JWT\",\"kid\":\"" + kid.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}";
        String signingInput = B64_ENC.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8))
                + "." + B64_ENC.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        try {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initSign(privateKey);
            sig.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            return signingInput + "." + B64_ENC.encodeToString(sig.sign());
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Failed to sign EdDSA JWT", e);
        }
    }

    public static VerifiedEdJwt verify(String jwt, PublicKey publicKey) {
        Objects.requireNonNull(jwt, "jwt");
        Objects.requireNonNull(publicKey, "publicKey");
        String[] parts = jwt.split("\\.", -1);
        if (parts.length != 3) {
            throw new IllegalArgumentException("JWT must contain 3 segments");
        }
        String headerJson = new String(B64_DEC.decode(parts[0]), StandardCharsets.UTF_8);
        if (!headerJson.contains("\"alg\":\"EdDSA\"")) {
            throw new SecurityException("JWT alg must be EdDSA");
        }
        byte[] sigBytes = B64_DEC.decode(parts[2]);
        if (sigBytes.length != 64) {
            throw new SecurityException("Invalid Ed25519 signature length: " + sigBytes.length);
        }
        String signingInput = parts[0] + "." + parts[1];
        try {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initVerify(publicKey);
            sig.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            if (!sig.verify(sigBytes)) {
                throw new SecurityException("EdDSA JWT signature verification failed");
            }
        } catch (GeneralSecurityException e) {
            throw new SecurityException("EdDSA JWT verification error", e);
        }
        String payloadJson = new String(B64_DEC.decode(parts[1]), StandardCharsets.UTF_8);
        return new VerifiedEdJwt(headerJson, payloadJson);
    }
}
