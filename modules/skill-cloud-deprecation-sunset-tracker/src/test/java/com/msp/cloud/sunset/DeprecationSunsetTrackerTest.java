package com.msp.cloud.sunset;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeprecationSunsetTrackerTest {

    @Test
    void emitsDeprecationAndSunsetHeadersAndCountsHits() {
        Instant now = Instant.parse("2026-06-01T00:00:00Z");
        Instant sunset = Instant.parse("2026-12-31T23:59:59Z");
        var tracker = new DeprecationSunsetTracker(Clock.fixed(now, ZoneOffset.UTC))
                .register("/v1/orders", Instant.parse("2026-01-01T00:00:00Z"), sunset, "/v2/orders");

        var advice = tracker.recordAndAdvise("/v1/orders", "mobile-app");
        assertTrue(advice.deprecated());
        assertFalse(advice.pastSunset());
        assertTrue(advice.headers().containsKey("Deprecation"));
        assertTrue(advice.headers().containsKey("Sunset"));
        assertEquals("</v2/orders>; rel=\"successor-version\"", advice.headers().get("Link"));
        assertEquals(1L, tracker.hitCount("/v1/orders", "mobile-app"));
    }

    @Test
    void marksPastSunsetAfterDeadline() {
        Instant now = Instant.parse("2027-01-02T00:00:00Z");
        var tracker = new DeprecationSunsetTracker(Clock.fixed(now, ZoneOffset.UTC))
                .register("/v1/old", Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2027-01-01T00:00:00Z"), null);
        assertTrue(tracker.recordAndAdvise("/v1/old", "c1").pastSunset());
    }

    @Test
    void returnsEmptyAdviceForActiveEndpoint() {
        var tracker = new DeprecationSunsetTracker(Clock.systemUTC());
        var advice = tracker.recordAndAdvise("/v2/orders", "web");
        assertFalse(advice.deprecated());
        assertTrue(advice.headers().isEmpty());
    }
}
