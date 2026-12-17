package com.msp.crypto.introspection;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Pure Java RFC 7662 OAuth2 Token Introspection response cache.
 * Stores SHA-256 hashed token keys, respects token {@code exp} and bounded max TTL,
 * and supports short-lived negative caching for inactive tokens.
 */
public final class OAuth2IntrospectionCache {

    public record IntrospectionResponse(
            boolean active,
            String subject,
            String clientId,
            Set<String> scopes,
            Instant expiresAt,
            Map<String, String> claims
    ) {
        public IntrospectionResponse {
            scopes = scopes == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(scopes));
            claims = claims == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(claims));
        }

        public static IntrospectionResponse inactive() {
            return new IntrospectionResponse(false, null, null, Set.of(), null, Map.of());
        }
    }

    private record CacheEntry(IntrospectionResponse response, Instant cachedUntil) {
        boolean isExpired(Instant now) {
            return !now.isBefore(cachedUntil);
        }
    }

    private final Clock clock;
    private final Duration maxPositiveTtl;
    private final Duration negativeTtl;
    private final int maxEntries;
    private final LinkedHashMap<String, CacheEntry> entries;

    public OAuth2IntrospectionCache(Clock clock, Duration maxPositiveTtl, Duration negativeTtl, int maxEntries) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.maxPositiveTtl = Objects.requireNonNull(maxPositiveTtl, "maxPositiveTtl");
        this.negativeTtl = Objects.requireNonNull(negativeTtl, "negativeTtl");
        if (maxPositiveTtl.isNegative() || negativeTtl.isNegative()) {
            throw new IllegalArgumentException("TTLs must be non-negative");
        }
        if (maxEntries <= 0) {
            throw new IllegalArgumentException("maxEntries must be positive");
        }
        this.maxEntries = maxEntries;
        this.entries = new LinkedHashMap<>(16, 0.75f, true);
    }

    public OAuth2IntrospectionCache(Duration maxPositiveTtl, Duration negativeTtl, int maxEntries) {
        this(Clock.systemUTC(), maxPositiveTtl, negativeTtl, maxEntries);
    }

    public synchronized Optional<IntrospectionResponse> get(String rawToken) {
        String key = hashToken(rawToken);
        CacheEntry entry = entries.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        if (entry.isExpired(now)) {
            entries.remove(key);
            return Optional.empty();
        }
        return Optional.of(entry.response());
    }

    public synchronized void put(String rawToken, IntrospectionResponse response) {
        Objects.requireNonNull(response, "response");
        Instant now = clock.instant();
        Instant expiry = computeExpiry(now, response);
        if (!expiry.isAfter(now)) {
            entries.remove(hashToken(rawToken));
            return;
        }
        String key = hashToken(rawToken);
        entries.put(key, new CacheEntry(response, expiry));
        evictIfNeeded(now);
    }

    public IntrospectionResponse getOrIntrospect(String rawToken, Function<String, IntrospectionResponse> loader) {
        Objects.requireNonNull(loader, "loader");
        Optional<IntrospectionResponse> cached = get(rawToken);
        if (cached.isPresent()) {
            return cached.get();
        }
        IntrospectionResponse loaded = Objects.requireNonNull(loader.apply(rawToken), "loader returned null");
        put(rawToken, loaded);
        return loaded;
    }

    public synchronized void invalidate(String rawToken) {
        entries.remove(hashToken(rawToken));
    }

    public synchronized int size() {
        evictExpired(clock.instant());
        return entries.size();
    }

    private Instant computeExpiry(Instant now, IntrospectionResponse response) {
        if (!response.active()) {
            return now.plus(negativeTtl);
        }
        Instant maxAllowed = now.plus(maxPositiveTtl);
        if (response.expiresAt() == null) {
            return maxAllowed;
        }
        return response.expiresAt().isBefore(maxAllowed) ? response.expiresAt() : maxAllowed;
    }

    private void evictIfNeeded(Instant now) {
        evictExpired(now);
        Iterator<Map.Entry<String, CacheEntry>> it = entries.entrySet().iterator();
        while (entries.size() > maxEntries && it.hasNext()) {
            it.next();
            it.remove();
        }
    }

    private void evictExpired(Instant now) {
        entries.entrySet().removeIf(e -> e.getValue().isExpired(now));
    }

    private static String hashToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("rawToken must not be blank");
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
