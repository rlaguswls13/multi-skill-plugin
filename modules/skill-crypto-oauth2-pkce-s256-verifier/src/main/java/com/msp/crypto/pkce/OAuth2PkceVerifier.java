package com.msp.crypto.pkce;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Objects;

/**
 * Pure Java 21 RFC 7636 OAuth 2.0 PKCE code_verifier / code_challenge (S256 & plain)
 * generator and constant-time verifier.
 */
public final class OAuth2PkceVerifier {

    public enum Method { S256, PLAIN }

    public record PkcePair(String codeVerifier, String codeChallenge, Method method) {}

    private static final SecureRandom RNG = new SecureRandom();
    private static final Base64.Encoder B64_URL = Base64.getUrlEncoder().withoutPadding();

    private OAuth2PkceVerifier() {}

    public static PkcePair generateS256() {
        return generateS256(32);
    }

    public static PkcePair generateS256(int randomBytes) {
        if (randomBytes < 32 || randomBytes > 96) {
            throw new IllegalArgumentException("randomBytes must be 32..96 to meet RFC 7636 length 43..128");
        }
        byte[] buf = new byte[randomBytes];
        RNG.nextBytes(buf);
        String verifier = B64_URL.encodeToString(buf);
        String challenge = computeS256Challenge(verifier);
        return new PkcePair(verifier, challenge, Method.S256);
    }

    public static String computeS256Challenge(String codeVerifier) {
        validateVerifierSyntax(codeVerifier);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return B64_URL.encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean verify(String codeVerifier, String expectedChallenge, Method method) {
        if (codeVerifier == null || expectedChallenge == null || method == null) return false;
        if (!isValidVerifierSyntax(codeVerifier)) return false;
        String computed = method == Method.S256 ? computeS256Challenge(codeVerifier) : codeVerifier;
        return MessageDigest.isEqual(
                computed.getBytes(StandardCharsets.US_ASCII),
                expectedChallenge.getBytes(StandardCharsets.US_ASCII));
    }

    public static boolean isValidVerifierSyntax(String verifier) {
        return verifier != null && verifier.length() >= 43 && verifier.length() <= 128
                && verifier.matches("^[A-Za-z0-9\\-._~]+$");
    }

    private static void validateVerifierSyntax(String verifier) {
        Objects.requireNonNull(verifier, "codeVerifier");
        if (!isValidVerifierSyntax(verifier)) {
            throw new IllegalArgumentException("Invalid RFC 7636 code_verifier syntax/length");
        }
    }
}
