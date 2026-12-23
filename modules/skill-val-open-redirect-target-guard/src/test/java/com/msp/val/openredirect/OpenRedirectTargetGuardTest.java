package com.msp.val.openredirect;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenRedirectTargetGuardTest {

    @Test
    void allowsRelativePathsAndAllowlistedHosts() {
        var hosts = Set.of("app.example.com");
        assertTrue(OpenRedirectTargetGuard.isSafeRedirect("/dashboard?tab=1", hosts));
        assertTrue(OpenRedirectTargetGuard.isSafeRedirect("https://APP.example.com/ok", hosts));
    }

    @Test
    void blocksProtocolRelativeAndExternalHosts() {
        var hosts = Set.of("app.example.com");
        assertFalse(OpenRedirectTargetGuard.isSafeRedirect("//evil.com/phish", hosts));
        assertFalse(OpenRedirectTargetGuard.isSafeRedirect("https://evil.com", hosts));
    }

    @Test
    void blocksJavascriptAndBackslashTricks() {
        assertFalse(OpenRedirectTargetGuard.isSafeRedirect("javascript:alert(1)", Set.of("app.example.com")));
        assertFalse(OpenRedirectTargetGuard.isSafeRedirect("/\\evil.com", Set.of("app.example.com")));
    }
}
