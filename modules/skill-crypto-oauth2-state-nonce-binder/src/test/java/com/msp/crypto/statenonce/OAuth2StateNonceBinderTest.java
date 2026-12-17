package com.msp.crypto.statenonce;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class OAuth2StateNonceBinderTest {

    private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);

    @Test
    void issuesAndVerifiesBoundStateToken() {
        Clock fixed = Clock.fixed(Instant.parse("2026-12-17T00:00:00Z"), ZoneOffset.UTC);
        var binder = new OAuth2StateNonceBinder(KEY, fixed);
        var issued = binder.issue("sess-42", Duration.ofMinutes(5));
        var verified = binder.verify(issued.stateToken(), "sess-42");
        assertEquals("sess-42", verified.sessionBinding());
        assertEquals(issued.nonce(), verified.nonce());
    }

    @Test
    void rejectsWrongSessionBindingOrTampering() {
        Clock fixed = Clock.fixed(Instant.parse("2026-12-17T00:00:00Z"), ZoneOffset.UTC);
        var binder = new OAuth2StateNonceBinder(KEY, fixed);
        var issued = binder.issue("sess-42", Duration.ofMinutes(5));
        assertThrows(SecurityException.class, () -> binder.verify(issued.stateToken(), "sess-99"));
        assertThrows(SecurityException.class, () -> binder.verify(issued.stateToken() + "X", "sess-42"));
    }

    @Test
    void rejectsExpiredToken() {
        var now = new AtomicReference<>(Instant.parse("2026-12-17T00:00:00Z"));
        Clock clk = new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return now.get(); }
        };
        var binder = new OAuth2StateNonceBinder(KEY, clk);
        var issued = binder.issue("sess-1", Duration.ofSeconds(10));
        now.set(now.get().plusSeconds(11));
        assertThrows(SecurityException.class, () -> binder.verify(issued.stateToken(), "sess-1"));
    }
}
