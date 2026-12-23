package com.msp.crypto.csrf;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsrfDoubleSubmitTokenGuardTest {

    private static final byte[] KEY = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);

    @Test
    void verifiesMatchingCookieAndHeaderForSession() {
        var guard = new CsrfDoubleSubmitTokenGuard(KEY);
        String token = guard.issueToken("sess-123");
        assertTrue(guard.verify("sess-123", token, token));
    }

    @Test
    void rejectsDifferentSessionOrMismatchedHeader() {
        var guard = new CsrfDoubleSubmitTokenGuard(KEY);
        String token = guard.issueToken("sess-123");
        assertFalse(guard.verify("sess-999", token, token));
        assertFalse(guard.verify("sess-123", token, token + "x"));
    }

    @Test
    void rejectsForgedUnsignedDoubleSubmitToken() {
        var guard = new CsrfDoubleSubmitTokenGuard(KEY);
        String forged = "attackerNonce.forgedMac";
        assertFalse(guard.verify("sess-123", forged, forged));
    }
}
