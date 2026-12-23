package com.msp.crypto.signedcookie;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignedCookieTamperGuardTest {

    private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);

    @Test
    void signsAndVerifiesValidCookie() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
        var guard = new SignedCookieTamperGuard(KEY, clock);
        String token = guard.sign("sid", "user=42", Duration.ofMinutes(10));
        assertEquals(Optional.of("user=42"), guard.verifyAndExtract("sid", token));
    }

    @Test
    void rejectsCookieSwappedToDifferentNameOrTampered() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
        var guard = new SignedCookieTamperGuard(KEY, clock);
        String token = guard.sign("sid", "role=user", Duration.ofMinutes(10));
        assertTrue(guard.verifyAndExtract("other", token).isEmpty());
        assertTrue(guard.verifyAndExtract("sid", "9" + token.substring(1)).isEmpty());
    }

    @Test
    void rejectsExpiredCookie() {
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        var issuer = new SignedCookieTamperGuard(KEY, Clock.fixed(t0, ZoneOffset.UTC));
        var verifier = new SignedCookieTamperGuard(KEY, Clock.fixed(t0.plusSeconds(61), ZoneOffset.UTC));
        String token = issuer.sign("sid", "abc", Duration.ofSeconds(60));
        assertTrue(verifier.verifyAndExtract("sid", token).isEmpty());
    }
}
