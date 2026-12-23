package com.msp.val.disposablemail;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DisposableEmailDomainGuardTest {

    @Test
    void blocksBuiltInDisposableDomainsAndSubdomains() {
        var guard = DisposableEmailDomainGuard.withDefaults();
        assertTrue(guard.isDisposable("user@mailinator.com"));
        assertTrue(guard.isDisposable("user@sub.yopmail.com"));
        assertFalse(guard.isDisposable("alice@company.co.kr"));
    }

    @Test
    void supportsCustomBlockedDomains() {
        var guard = new DisposableEmailDomainGuard(Set.of("burner.test"));
        assertTrue(guard.isDisposable("x@burner.test"));
    }

    @Test
    void handlesBlankAndNullGracefully() {
        var guard = DisposableEmailDomainGuard.withDefaults();
        assertFalse(guard.isDisposable(null));
        assertFalse(guard.isDisposable("   "));
    }
}
