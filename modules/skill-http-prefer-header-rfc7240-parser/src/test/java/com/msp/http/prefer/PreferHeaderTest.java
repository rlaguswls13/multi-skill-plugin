package com.msp.http.prefer;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.*;

class PreferHeaderTest {

    @Test
    void parsesStandardRfc7240Preferences() {
        PreferHeader header = PreferHeader.parse(
                "respond-async, return=minimal, wait=10, handling=lenient"
        );

        assertTrue(header.respondAsync());
        assertEquals(Optional.of(ReturnPreference.MINIMAL), header.returnPreference());
        assertEquals(OptionalLong.of(10L), header.waitSeconds());
        assertEquals(Optional.of(HandlingPreference.LENIENT), header.handlingPreference());
    }

    @Test
    void parsesCustomPreferencesWithQuotedValuesAndParameters() {
        PreferHeader header = PreferHeader.parse(
                "foo=\"bar, baz; qux\"; p1=val1; p2=\"semi;colon\", return=representation; include=\"https://example.org/ext\""
        );

        Preference foo = header.get("foo").orElseThrow();
        assertEquals("bar, baz; qux", foo.value());
        assertEquals(Optional.of("val1"), foo.parameter("p1"));
        assertEquals(Optional.of("semi;colon"), foo.parameter("p2"));

        Preference ret = header.get("return").orElseThrow();
        assertEquals("representation", ret.value());
        assertEquals(Optional.of("https://example.org/ext"), ret.parameter("include"));
    }

    @Test
    void firstOccurrenceWinsWhenDuplicatePreferencesAppearPerRfc7240() {
        PreferHeader header = PreferHeader.parseAll(List.of(
                "return=minimal, wait=5",
                "return=representation, wait=30"
        ));

        assertEquals(Optional.of(ReturnPreference.MINIMAL), header.returnPreference());
        assertEquals(OptionalLong.of(5L), header.waitSeconds());
    }

    @Test
    void buildsPreferenceAppliedHeaderOmittingParameters() {
        PreferHeader req = PreferHeader.parse(
                "respond-async, return=representation; include=\"meta\", wait=15, handling=strict"
        );

        PreferenceAppliedHeader applied = req.toPreferenceApplied(List.of("return", "wait"));
        assertEquals("return=representation, wait=15", applied.toHeaderValue());
        assertTrue(applied.isApplied("return"));
        assertTrue(applied.isApplied("wait"));
        assertFalse(applied.isApplied("respond-async"));

        PreferenceAppliedHeader reparsed = PreferenceAppliedHeader.parse(applied.toHeaderValue());
        assertEquals("representation", reparsed.get("return").orElseThrow().value());
        assertEquals("15", reparsed.get("wait").orElseThrow().value());
    }

    @Test
    void builderFormatsAndRoundTripsCleanly() {
        PreferHeader built = PreferHeader.builder()
                .respondAsync()
                .returnPreference(ReturnPreference.REPRESENTATION)
                .waitSeconds(20)
                .handling(HandlingPreference.STRICT)
                .custom("odata.maxpagesize", "50", Map.of("note", "a, b"))
                .build();

        String raw = built.toHeaderValue();
        PreferHeader parsed = PreferHeader.parse(raw);

        assertTrue(parsed.respondAsync());
        assertEquals(Optional.of(ReturnPreference.REPRESENTATION), parsed.returnPreference());
        assertEquals(OptionalLong.of(20L), parsed.waitSeconds());
        assertEquals(Optional.of(HandlingPreference.STRICT), parsed.handlingPreference());
        assertEquals("50", parsed.get("odata.maxpagesize").orElseThrow().value());
        assertEquals(Optional.of("a, b"), parsed.get("odata.maxpagesize").orElseThrow().parameter("note"));
    }

    @Test
    void rejectsMalformedSyntaxAndHandlesInvalidWaitGracefully() {
        assertThrows(IllegalArgumentException.class, () -> PreferHeader.parse("foo=\"unterminated"));
        assertThrows(IllegalArgumentException.class, () -> PreferHeader.parse("bad token=1"));
        assertThrows(IllegalArgumentException.class, () -> PreferHeader.builder().waitSeconds(-1));

        PreferHeader nonNumericWait = PreferHeader.parse("wait=abc");
        assertTrue(nonNumericWait.waitSeconds().isEmpty());
    }
}
