package com.msp.http.sunset;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.*;

class ApiLifecycleHeadersTest {

    @Test
    void buildAndParseFullLifecycleHeaders() {
        Instant dep = Instant.parse("2026-01-01T00:00:00Z");
        Instant sun = Instant.parse("2026-12-31T23:59:59Z");

        ApiLifecycleHeaders built = ApiLifecycleHeaders.builder()
                .deprecatedAt(dep)
                .sunsetAt(sun)
                .deprecationLink("https://api.example.com/docs/deprecation")
                .sunsetLink("https://api.example.com/docs/v2-migration")
                .build();

        Map<String, String> headers = built.toHttpHeaders();
        assertEquals("@1767225600", headers.get("Deprecation"));
        assertEquals("Thu, 31 Dec 2026 23:59:59 GMT", headers.get("Sunset"));
        assertEquals(
                "<https://api.example.com/docs/deprecation>; rel=\"deprecation\", "
                        + "<https://api.example.com/docs/v2-migration>; rel=\"sunset\"",
                headers.get("Link")
        );

        ApiLifecycleHeaders parsed = ApiLifecycleHeaders.parse(headers);
        assertEquals(Optional.of(dep), parsed.deprecatedAt());
        assertEquals(Optional.of(sun), parsed.sunsetAt());
        assertEquals(Optional.of("https://api.example.com/docs/v2-migration"), parsed.sunsetLink());
        assertEquals(Optional.of("https://api.example.com/docs/deprecation"), parsed.deprecationLink());
    }

    @Test
    void evaluatesLifecycleStatusAcrossTimeline() {
        Instant dep = Instant.parse("2026-06-01T00:00:00Z");
        Instant sun = Instant.parse("2026-07-01T00:00:00Z");

        ApiLifecycleHeaders lifecycle = ApiLifecycleHeaders.builder()
                .deprecatedAt(dep)
                .sunsetAt(sun)
                .build();

        Clock beforeDep = Clock.fixed(Instant.parse("2026-05-01T00:00:00Z"), ZoneOffset.UTC);
        assertFalse(lifecycle.isDeprecated(beforeDep));
        assertFalse(lifecycle.isSunsetPassed(beforeDep));
        assertEquals(ApiLifecycleStatus.ACTIVE, lifecycle.evaluateStatus(beforeDep));
        assertEquals(OptionalLong.of(61L), lifecycle.daysUntilSunset(beforeDep));

        Clock duringDep = Clock.fixed(Instant.parse("2026-06-15T00:00:00Z"), ZoneOffset.UTC);
        assertTrue(lifecycle.isDeprecated(duringDep));
        assertFalse(lifecycle.isSunsetPassed(duringDep));
        assertEquals(ApiLifecycleStatus.DEPRECATED, lifecycle.evaluateStatus(duringDep));
        assertEquals(OptionalLong.of(16L), lifecycle.daysUntilSunset(duringDep));

        Clock afterSunset = Clock.fixed(Instant.parse("2026-07-11T00:00:00Z"), ZoneOffset.UTC);
        assertTrue(lifecycle.isDeprecated(afterSunset));
        assertTrue(lifecycle.isSunsetPassed(afterSunset));
        assertEquals(ApiLifecycleStatus.SUNSET_PASSED, lifecycle.evaluateStatus(afterSunset));
        assertEquals(OptionalLong.of(-10L), lifecycle.daysUntilSunset(afterSunset));
    }

    @Test
    void supportsBooleanTrueAndLegacyHttpDateDeprecation() {
        ApiLifecycleHeaders boolParsed = ApiLifecycleHeaders.parse(Map.of("deprecation", "true"));
        assertTrue(boolParsed.hasDeprecationFlag());
        assertTrue(boolParsed.isDeprecated(Instant.EPOCH));
        assertEquals("true", boolParsed.toHttpHeaders().get("Deprecation"));
        assertEquals(OptionalLong.empty(), boolParsed.daysUntilSunset(Instant.EPOCH));

        ApiLifecycleHeaders httpDateParsed = ApiLifecycleHeaders.parse(Map.of(
                "Deprecation", "Sun, 11 Nov 2018 23:59:59 GMT"
        ));
        assertEquals(Optional.of(Instant.parse("2018-11-11T23:59:59Z")), httpDateParsed.deprecatedAt());
        assertTrue(httpDateParsed.isDeprecated(Instant.parse("2019-01-01T00:00:00Z")));
    }

    @Test
    void extractsSunsetLinkFromMultiEntryLinkHeader() {
        String linkHeader = "<https://api.example.com/v1/items?page=2>; rel=\"next\", "
                + "<https://api.example.com/sunset-guide>; rel=\"sunset\"; type=\"text/html\"";

        assertEquals(
                Optional.of("https://api.example.com/sunset-guide"),
                ApiLifecycleHeaders.extractLinkByRel(linkHeader, "sunset")
        );
        assertEquals(
                Optional.of("https://api.example.com/v1/items?page=2"),
                ApiLifecycleHeaders.extractLinkByRel(linkHeader, "next")
        );
        assertEquals(Optional.empty(), ApiLifecycleHeaders.extractLinkByRel(linkHeader, "deprecation"));
    }

    @Test
    void sunsetLinkAndDeprecationLinkFormatHelpers() {
        assertEquals(
                "<https://docs.example.com/sunset>; rel=\"sunset\"",
                ApiLifecycleHeaders.formatSunsetLink("https://docs.example.com/sunset")
        );
        assertEquals(
                "<https://docs.example.com/dep>; rel=\"deprecation\"",
                ApiLifecycleHeaders.formatDeprecationLink("https://docs.example.com/dep")
        );
    }

    @Test
    void rejectsMalformedDatesAndHeaderInjection() {
        assertThrows(IllegalArgumentException.class, () -> ApiLifecycleHeaders.parseSunset("not-a-date"));
        assertThrows(IllegalArgumentException.class, () -> ApiLifecycleHeaders.parse(Map.of("Deprecation", "@abc")));
        assertThrows(IllegalArgumentException.class, () ->
                ApiLifecycleHeaders.formatSunsetLink("https://a.com\r\nX-Evil: 1"));
        assertThrows(IllegalArgumentException.class, () ->
                ApiLifecycleHeaders.formatSunsetLink("https://a.com/<script>"));
    }
}
