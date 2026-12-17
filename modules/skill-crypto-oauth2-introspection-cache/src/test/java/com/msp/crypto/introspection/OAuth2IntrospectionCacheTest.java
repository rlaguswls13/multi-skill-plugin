package com.msp.crypto.introspection;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class OAuth2IntrospectionCacheTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void cachesActiveResponseUpToTokenExpOrMaxTtl() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        OAuth2IntrospectionCache cache = new OAuth2IntrospectionCache(
                mutableClock(now), Duration.ofSeconds(60), Duration.ofSeconds(10), 100);
        AtomicInteger calls = new AtomicInteger();

        var resp = new OAuth2IntrospectionCache.IntrospectionResponse(
                true, "user-1", "client-a", Set.of("read", "write"),
                now.get().plusSeconds(30), Map.of("iss", "https://auth.example"));

        var first = cache.getOrIntrospect("tok_secret_1", t -> {
            calls.incrementAndGet();
            return resp;
        });
        var second = cache.getOrIntrospect("tok_secret_1", t -> {
            calls.incrementAndGet();
            return resp;
        });
        assertEquals(1, calls.get());
        assertTrue(first.active());
        assertEquals("user-1", second.subject());

        now.set(now.get().plusSeconds(31));
        assertTrue(cache.get("tok_secret_1").isEmpty());
    }

    @Test
    void negativeCachesInactiveTokenForShortTtl() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        OAuth2IntrospectionCache cache = new OAuth2IntrospectionCache(
                mutableClock(now), Duration.ofSeconds(60), Duration.ofSeconds(5), 100);
        AtomicInteger calls = new AtomicInteger();

        cache.getOrIntrospect("revoked_tok", t -> {
            calls.incrementAndGet();
            return OAuth2IntrospectionCache.IntrospectionResponse.inactive();
        });
        cache.getOrIntrospect("revoked_tok", t -> {
            calls.incrementAndGet();
            return OAuth2IntrospectionCache.IntrospectionResponse.inactive();
        });
        assertEquals(1, calls.get());

        now.set(now.get().plusSeconds(6));
        assertTrue(cache.get("revoked_tok").isEmpty());
    }

    @Test
    void enforcesMaxEntriesLruEvictionAndInvalidation() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        OAuth2IntrospectionCache cache = new OAuth2IntrospectionCache(
                mutableClock(now), Duration.ofSeconds(60), Duration.ofSeconds(5), 2);
        var active = new OAuth2IntrospectionCache.IntrospectionResponse(
                true, "u", "c", Set.of(), now.get().plusSeconds(60), Map.of());

        cache.put("tok1", active);
        cache.put("tok2", active);
        cache.get("tok1");
        cache.put("tok3", active);

        assertEquals(2, cache.size());
        assertTrue(cache.get("tok1").isPresent());
        assertTrue(cache.get("tok2").isEmpty());

        cache.invalidate("tok1");
        assertTrue(cache.get("tok1").isEmpty());
    }
}
