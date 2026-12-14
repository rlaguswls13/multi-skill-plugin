package com.msp.crypto.jwtecdsa;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.Objects;

/**
 * Pure Java 21 RFC 7515/7518 JWT signer and verifier for ECDSA ES256 (P-256) and ES384 (P-384).
 * Uses JCA's standard {@code *inP1363Format} algorithms for exact JWS R||S signature layout.
 */
public final class JwtEcdsaSigner {

    public enum Algorithm {
        ES256("ES256", "secp256r1", "SHA256withECDSAinP1363Format", 64),
        ES384("ES384", "secp384r1", "SHA384withECDSAinP1363Format", 96);

        private final String jwaName;
        private final String curveName;
        private final String jcaAlg;
        private final int signatureLength;

        Algorithm(String jwaName, String curveName, String jcaAlg, int signatureLength) {
            this.jwaName = jwaName;
            this.curveName = curveName;
            this.jcaAlg = jcaAlg;
            this.signatureLength = signatureLength;
        }

        public String jwaName() { return jwaName; }
        public String curveName() { return curveName; }
        public String jcaAlg() { return jcaAlg; }
        public int signatureLength() { return signatureLength; }
    }

    public record VerifiedJwt(String headerJson, String payloadJson, Algorithm algorithm) {}

    private static final Base64.Encoder B64_ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_DEC = Base64.getUrlDecoder();

    private JwtEcdsaSigner() {}

    public static KeyPair generateKeyPair(Algorithm algorithm) {
        Objects.requireNonNull(algorithm, "algorithm");
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
            kpg.initialize(new ECGenParameterSpec(algorithm.curveName()));
            return kpg.generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to generate EC key pair for " + algorithm, e);
        }
    }

    public static String sign(String payloadJson, PrivateKey privateKey, Algorithm algorithm) {
        return sign(payloadJson, null, privateKey, algorithm);
    }

    public static String sign(String payloadJson, String kid, PrivateKey privateKey, Algorithm algorithm) {
        Objects.requireNonNull(payloadJson, "payloadJson");
        Objects.requireNonNull(privateKey, "privateKey");
        Objects.requireNonNull(algorithm, "algorithm");
        String headerJson = (kid == null || kid.isBlank())
                ? "{\"alg\":\"" + algorithm.jwaName() + "\",\"typ\":\"JWT\"}"
                : "{\"alg\":\"" + algorithm.jwaName() + "\",\"typ\":\"JWT\",\"kid\":\"" + escapeJson(kid) + "\"}";
        String signingInput = B64_ENC.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8))
                + "." + B64_ENC.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        try {
            Signature sig = Signature.getInstance(algorithm.jcaAlg());
            sig.initSign(privateKey);
            sig.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            byte[] signatureBytes = sig.sign();
            return signingInput + "." + B64_ENC.encodeToString(signatureBytes);
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Failed to sign JWT with " + algorithm, e);
        }
    }

    public static VerifiedJwt verify(String jwt, PublicKey publicKey, Algorithm expectedAlgorithm) {
        Objects.requireNonNull(jwt, "jwt");
        Objects.requireNonNull(publicKey, "publicKey");
        Objects.requireNonNull(expectedAlgorithm, "expectedAlgorithm");
        String[] parts = jwt.split("\\.", -1);
        if (parts.length != 3) {
            throw new IllegalArgumentException("JWT must have 3 dot-separated segments");
        }
        String headerJson = new String(B64_DEC.decode(parts[0]), StandardCharsets.UTF_8);
        if (!headerJson.contains("\"alg\":\"" + expectedAlgorithm.jwaName() + "\"")) {
            throw new SecurityException("JWT alg header mismatch, expected " + expectedAlgorithm.jwaName());
        }
        byte[] sigBytes = B64_DEC.decode(parts[2]);
        if (sigBytes.length != expectedAlgorithm.signatureLength()) {
            throw new SecurityException("Invalid P1363 signature length: " + sigBytes.length);
        }
        String signingInput = parts[0] + "." + parts[1];
        try {
            Signature sig = Signature.getInstance(expectedAlgorithm.jcaAlg());
            sig.initVerify(publicKey);
            sig.update(signingInput.getBytes(StandardCharsets.US_ASCII));
            if (!sig.verify(sigBytes)) {
                throw new SecurityException("ECDSA JWT signature verification failed");
            }
        } catch (GeneralSecurityException e) {
            throw new SecurityException("ECDSA JWT verification error", e);
        }
        String payloadJson = new String(B64_DEC.decode(parts[1]), StandardCharsets.UTF_8);
        return new VerifiedJwt(headerJson, payloadJson, expectedAlgorithm);
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
