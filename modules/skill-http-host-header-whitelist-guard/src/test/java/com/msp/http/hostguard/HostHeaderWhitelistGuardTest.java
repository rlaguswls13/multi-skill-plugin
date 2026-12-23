package com.msp.http.hostguard;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostHeaderWhitelistGuardTest {

    @Test
    void allowsExactAndWildcardSubdomainsWithOptionalPort() {
        var guard = new HostHeaderWhitelistGuard(Set.of("example.com", "*.api.example.com"));
        assertTrue(guard.isAllowed("example.com"));
        assertTrue(guard.isAllowed("EXAMPLE.COM:443"));
        assertTrue(guard.isAllowed("v2.api.example.com:8443"));
    }

    @Test
    void rejectsSpoofedOrInjectedHosts() {
        var guard = new HostHeaderWhitelistGuard(Set.of("example.com", "*.example.com"));
        assertFalse(guard.isAllowed("evil.com"));
        assertFalse(guard.isAllowed("example.com@evil.com"));
        assertFalse(guard.isAllowed("example.com/evil"));
        assertFalse(guard.isAllowed("evil-example.com"));
    }

    @Test
    void rejectsInvalidPortNumbers() {
        var guard = new HostHeaderWhitelistGuard(Set.of("example.com"));
        assertFalse(guard.isAllowed("example.com:99999"));
        assertFalse(guard.isAllowed("example.com:abc"));
    }
}
