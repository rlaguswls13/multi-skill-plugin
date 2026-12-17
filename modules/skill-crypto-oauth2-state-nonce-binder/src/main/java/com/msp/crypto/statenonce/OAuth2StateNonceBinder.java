package com.msp.crypto.statenonce;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;

/**
 * Issues and verifies stateless, HMAC-SHA256 authenticated OAuth2 CSRF {@code state} tokens
 * bound to a session/client ID and an OIDC {@code nonce} with strict TTL expiration.
 */
public final class OAuth2StateNonceBinder {

    public record BoundToken(String stateToken, String nonce, Instant expiresAt) {}

    public record VerifiedState(String sessionBinding, String nonce, Instant expiresAt) {}

    private static final SecureRandom RNG = new SecureRandom();
    private static final Base64.Encoder B64_ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_DEC = Base64.getUrlDecoder();

    private final byte[] secretKey;
    private final Clock clock;

    public OAuth2StateNonceBinder(byte[] secretKey, Clock clock) {
        Objects.requireNonNull(secretKey, "secretKey");
        if (secretKey.length < 16) throw new IllegalArgumentException("secretKey must be at least 16 bytes");
        this.secretKey = secretKey.clone();
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public BoundToken issue(String sessionBinding, Duration ttl) {
        Objects.requireNonNull(sessionBinding, "sessionBinding");
        Objects.requireNonNull(ttl, "ttl");
        if (ttl.isNegative() || ttl.isZero()) throw new IllegalArgumentException("ttl must be positive");
        byte[] nonceBytes = new byte[16];
        RNG.nextBytes(nonceBytes);
        String nonce = B64_ENC.encodeToString(nonceBytes);
        Instant exp = Instant.now(clock).plus(ttl);
        String payload = B64_ENC.encodeToString(
                (sessionBinding + "|" + nonce + "|" + exp.getEpochSecond()).getBytes(StandardCharsets.UTF_8));
        String sig = B64_ENC.encodeToString(hmacSha256(payload.getBytes(StandardCharsets.US_ASCII)));
        return new BoundToken(payload + "." + sig, nonce, exp);
    }

    public VerifiedState verify(String stateToken, String expectedSessionBinding) {
        Objects.requireNonNull(stateToken, "stateToken");
        Objects.requireNonNull(expectedSessionBinding, "expectedSessionBinding");
        String[] parts = stateToken.split("\\.", -1);
        if (parts.length != 2) throw new SecurityException("Malformed state token");
        byte[] expectedSig = hmacSha256(parts[0].getBytes(StandardCharsets.US_ASCII));
        byte[] actualSig = B64_DEC.decode(parts[1]);
        if (!MessageDigest.isEqual(expectedSig, actualSig)) {
            throw new SecurityException("Invalid state token signature");
        }
        String decoded = new String(B64_DEC.decode(parts[0]), StandardCharsets.UTF_8);
        String[] fields = decoded.split("\\|", -1);
        if (fields.length != 3) throw new SecurityException("Malformed state payload");
        if (!MessageDigest.isEqual(fields[0].getBytes(StandardCharsets.UTF_8),
                expectedSessionBinding.getBytes(StandardCharsets.UTF_8))) {
            throw new SecurityException("Session binding mismatch (possible CSRF)");
        }
        Instant exp = Instant.ofEpochSecond(Long.parseLong(fields[2]));
        if (Instant.now(clock).isAfter(exp)) {
            throw new SecurityException("State token expired at " + exp);
        }
        return new VerifiedState(fields[0], fields[1], exp);
    }

    private byte[] hmacSha256(byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey, "HmacSHA256"));
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
