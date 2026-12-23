package com.msp.crypto.signedurl;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignedUrlExpiryGeneratorTest {

    private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);

    @Test
    void signsAndVerifiesUrlWithIpBinding() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
        var gen = new SignedUrlExpiryGenerator(KEY, clock);
        String url = gen.signUrl("https://cdn.example.com/file.pdf?dl=1", Duration.ofMinutes(5), "203.0.113.10");
        assertTrue(gen.verifyUrl(url, "203.0.113.10"));
        assertFalse(gen.verifyUrl(url, "203.0.113.99"));
    }

    @Test
    void rejectsExpiredUrl() {
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        var issuer = new SignedUrlExpiryGenerator(KEY, Clock.fixed(t0, ZoneOffset.UTC));
        var verifier = new SignedUrlExpiryGenerator(KEY, Clock.fixed(t0.plusSeconds(120), ZoneOffset.UTC));
        String url = issuer.signUrl("https://cdn.example.com/a.png", Duration.ofSeconds(60), null);
        assertFalse(verifier.verifyUrl(url, null));
    }

    @Test
    void rejectsTamperedPath() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
        var gen = new SignedUrlExpiryGenerator(KEY, clock);
        String url = gen.signUrl("https://cdn.example.com/a.png", Duration.ofMinutes(5), null);
        assertFalse(gen.verifyUrl(url.replace("a.png", "b.png"), null));
    }
}
