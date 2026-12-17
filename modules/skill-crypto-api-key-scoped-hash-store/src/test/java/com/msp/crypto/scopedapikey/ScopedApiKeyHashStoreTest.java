package com.msp.crypto.scopedapikey;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ScopedApiKeyHashStoreTest {

    @Test
    void issuesAndAuthenticatesScopedKey() {
        Clock fixed = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        ScopedApiKeyHashStore store = new ScopedApiKeyHashStore(fixed);

        var issued = store.issue("sk_live", Set.of("orders:read", "orders:write"),
                Instant.parse("2026-01-02T00:00:00Z"));
        assertTrue(issued.rawSecretKey().startsWith("sk_live_"));

        assertTrue(store.authenticate(issued.rawSecretKey(), "orders:read").isPresent());
        assertTrue(store.authenticate(issued.rawSecretKey(), "billing:admin").isEmpty());
        assertTrue(store.authenticate(issued.rawSecretKey() + "x", "orders:read").isEmpty());
    }

    @Test
    void rejectsRevokedKeys() {
        ScopedApiKeyHashStore store = new ScopedApiKeyHashStore();
        var issued = store.issue("sk_test", Set.of("read"), null);
        assertTrue(store.authenticate(issued.rawSecretKey(), "read").isPresent());

        assertTrue(store.revoke(issued.keyId()));
        assertTrue(store.authenticate(issued.rawSecretKey(), "read").isEmpty());
    }

    @Test
    void rejectsExpiredKeys() {
        Clock fixed = Clock.fixed(Instant.parse("2026-01-02T00:00:00Z"), ZoneOffset.UTC);
        ScopedApiKeyHashStore store = new ScopedApiKeyHashStore(fixed);
        var issued = store.issue("sk_exp", Set.of("read"), Instant.parse("2026-01-02T00:00:00Z"));
        assertTrue(store.authenticate(issued.rawSecretKey(), "read").isEmpty());
    }
}
