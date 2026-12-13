package com.msp.http.ratelimitheader;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitHeadersTest {

    @Test
    void buildAndParseStandardIetfHeadersWithPolicies() {
        RateLimitHeaders built = RateLimitHeaders.builder()
                .limit(100)
                .remaining(25)
                .resetSeconds(42)
                .addPolicy(100, 60)
                .addPolicy(1000, 3600)
                .build();

        Map<String, String> headers = built.toIetfHeaders();
        assertEquals("100", headers.get("RateLimit-Limit"));
        assertEquals("25", headers.get("RateLimit-Remaining"));
        assertEquals("42", headers.get("RateLimit-Reset"));
        assertEquals("100;w=60, 1000;w=3600", headers.get("RateLimit-Policy"));

        RateLimitHeaders parsed = RateLimitHeaders.parseIetf(headers);
        assertEquals(built, parsed);
        assertFalse(parsed.isExhausted());
        assertEquals(0.75, parsed.usageRatio(), 1e-6);
    }

    @Test
    void buildAndParseLegacyXRateLimitHeaders() {
        RateLimitHeaders built = RateLimitHeaders.of(500, 0, 15);
        Map<String, String> legacy = built.toLegacyHeaders();
        assertEquals("500", legacy.get("X-RateLimit-Limit"));
        assertEquals("0", legacy.get("X-RateLimit-Remaining"));
        assertEquals("15", legacy.get("X-RateLimit-Reset"));

        RateLimitHeaders parsed = RateLimitHeaders.parseLegacy(legacy);
        assertEquals(500, parsed.limit());
        assertEquals(0, parsed.remaining());
        assertEquals(15, parsed.resetSeconds());
        assertTrue(parsed.isExhausted());
        assertEquals(1.0, parsed.usageRatio(), 1e-6);
    }

    @Test
    void autoParsePrefersIetfAndFallsBackToLegacyCaseInsensitively() {
        Map<String, String> mixed = Map.of(
                "ratelimit-limit", "200",
                "ratelimit-remaining", "150",
                "ratelimit-reset", "30",
                "x-ratelimit-limit", "999",
                "x-ratelimit-remaining", "999",
                "x-ratelimit-reset", "999"
        );
        RateLimitHeaders preferred = RateLimitHeaders.parse(mixed);
        assertEquals(200, preferred.limit());
        assertEquals(150, preferred.remaining());

        Map<String, String> legacyOnly = Map.of(
                "x-ratelimit-limit", "60",
                "x-ratelimit-remaining", "12",
                "x-ratelimit-reset", "45"
        );
        RateLimitHeaders fallback = RateLimitHeaders.parse(legacyOnly);
        assertEquals(60, fallback.limit());
        assertEquals(12, fallback.remaining());
        assertEquals(45, fallback.resetSeconds());
    }

    @Test
    void namedPolicyParsingAndFormatting() {
        List<RateLimitPolicy> policies = RateLimitPolicy.parseAll("\"burst\";q=50;w=10, \"hourly\";q=1000;w=3600");
        assertEquals(2, policies.size());
        assertEquals(Optional.of("burst"), policies.get(0).name());
        assertEquals(50, policies.get(0).quota());
        assertEquals(10, policies.get(0).windowSeconds());
        assertEquals("\"burst\";q=50;w=10, \"hourly\";q=1000;w=3600", RateLimitPolicy.formatAll(policies));
    }

    @Test
    void legacyEpochResetAndDualStackHeaders() {
        Clock fixed = Clock.fixed(Instant.ofEpochSecond(1_700_000_000L), ZoneOffset.UTC);
        RateLimitHeaders rl = RateLimitHeaders.builder()
                .limit(100)
                .remaining(90)
                .resetSeconds(60)
                .addNamedPolicy("default", 100, 60)
                .build();

        Map<String, String> epochHeaders = rl.toLegacyHeadersWithEpochReset(fixed);
        assertEquals("1700000060", epochHeaders.get("X-RateLimit-Reset"));

        Map<String, String> dual = rl.toAllHeaders();
        assertTrue(dual.containsKey("RateLimit-Limit"));
        assertTrue(dual.containsKey("RateLimit-Policy"));
        assertTrue(dual.containsKey("X-RateLimit-Limit"));
    }

    @Test
    void rejectsNegativeAndMalformedHeaders() {
        assertThrows(IllegalArgumentException.class, () -> RateLimitHeaders.of(-1, 10, 10));
        assertThrows(IllegalArgumentException.class, () -> RateLimitHeaders.of(10, -1, 10));
        assertThrows(IllegalArgumentException.class, () -> RateLimitHeaders.of(10, 10, -1));
        assertThrows(IllegalArgumentException.class, () -> RateLimitHeaders.parse(Map.of("RateLimit-Limit", "10")));
        assertThrows(IllegalArgumentException.class, () -> RateLimitPolicy.parseAll("100;w=0"));
        assertThrows(IllegalArgumentException.class, () -> RateLimitPolicy.parseAll("100;invalid"));
    }
}
