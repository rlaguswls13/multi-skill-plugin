package com.msp.crypto.signedcookie;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;

/**
 * Wraps HTTP cookie values with an HMAC-SHA256 signature and optional expiration epoch
 * to prevent client-side cookie tampering.
 */
public final class SignedCookieTamperGuard {

    private static final Base64.Encoder B64U = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64U_DEC = Base64.getUrlDecoder();

    private final byte[] secretKey;
    private final Clock clock;

    public SignedCookieTamperGuard(byte[] secretKey, Clock clock) {
        Objects.requireNonNull(secretKey, "secretKey must not be null");
        if (secretKey.length < 16) {
            throw new IllegalArgumentException("secretKey must be at least 16 bytes");
        }
        this.secretKey = secretKey.clone();
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public String sign(String cookieName, String value, Duration ttl) {
        Objects.requireNonNull(cookieName, "cookieName must not be null");
        Objects.requireNonNull(value, "value must not be null");
        long exp = ttl == null ? 0L : clock.instant().plus(ttl).getEpochSecond();
        String payload = exp + ":" + B64U.encodeToString(value.getBytes(StandardCharsets.UTF_8));
        String sig = macB64(cookieName + "=" + payload);
        return payload + "." + sig;
    }

    public Optional<String> verifyAndExtract(String cookieName, String signedCookie) {
        if (cookieName == null || signedCookie == null) {
            return Optional.empty();
        }
        int dot = signedCookie.lastIndexOf('.');
        if (dot <= 0 || dot == signedCookie.length() - 1) {
            return Optional.empty();
        }
        String payload = signedCookie.substring(0, dot);
        String sig = signedCookie.substring(dot + 1);
        String expected = macB64(cookieName + "=" + payload);
        if (!MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                sig.getBytes(StandardCharsets.US_ASCII))) {
            return Optional.empty();
        }
        int colon = payload.indexOf(':');
        if (colon <= 0) {
            return Optional.empty();
        }
        try {
            long exp = Long.parseLong(payload.substring(0, colon));
            if (exp > 0L && clock.instant().getEpochSecond() > exp) {
                return Optional.empty();
            }
            byte[] raw = B64U_DEC.decode(payload.substring(colon + 1));
            return Optional.of(new String(raw, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private String macB64(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey, "HmacSHA256"));
            return B64U.encodeToString(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }
}
