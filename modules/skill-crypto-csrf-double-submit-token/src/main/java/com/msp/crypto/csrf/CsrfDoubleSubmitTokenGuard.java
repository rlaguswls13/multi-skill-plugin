package com.msp.crypto.csrf;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Objects;

/**
 * Stateless HMAC-signed Double-Submit Cookie CSRF protection bound to a session identifier.
 */
public final class CsrfDoubleSubmitTokenGuard {

    private static final Base64.Encoder B64U = Base64.getUrlEncoder().withoutPadding();
    private static final SecureRandom RNG = new SecureRandom();

    private final byte[] secretKey;

    public CsrfDoubleSubmitTokenGuard(byte[] secretKey) {
        Objects.requireNonNull(secretKey, "secretKey must not be null");
        if (secretKey.length < 16) {
            throw new IllegalArgumentException("secretKey must be at least 16 bytes");
        }
        this.secretKey = secretKey.clone();
    }

    public String issueToken(String sessionId) {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        if (sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId must not be blank");
        }
        byte[] nonceBytes = new byte[16];
        RNG.nextBytes(nonceBytes);
        String nonce = B64U.encodeToString(nonceBytes);
        String mac = computeMac(sessionId, nonce);
        return nonce + "." + mac;
    }

    public boolean verify(String sessionId, String cookieToken, String headerToken) {
        if (sessionId == null || cookieToken == null || headerToken == null) {
            return false;
        }
        if (!MessageDigest.isEqual(
                cookieToken.getBytes(StandardCharsets.US_ASCII),
                headerToken.getBytes(StandardCharsets.US_ASCII))) {
            return false;
        }
        int dot = cookieToken.indexOf('.');
        if (dot <= 0 || dot == cookieToken.length() - 1) {
            return false;
        }
        String nonce = cookieToken.substring(0, dot);
        String providedMac = cookieToken.substring(dot + 1);
        String expectedMac = computeMac(sessionId, nonce);
        return MessageDigest.isEqual(
                expectedMac.getBytes(StandardCharsets.US_ASCII),
                providedMac.getBytes(StandardCharsets.US_ASCII));
    }

    private String computeMac(String sessionId, String nonce) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey, "HmacSHA256"));
            String input = sessionId.length() + ":" + sessionId + "|" + nonce;
            return B64U.encodeToString(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }
}
