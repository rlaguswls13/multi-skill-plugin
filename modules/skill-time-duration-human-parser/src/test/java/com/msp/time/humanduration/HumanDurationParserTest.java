package com.msp.time.humanduration;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class HumanDurationParserTest {

    @Test
    void parsesCompactAndSpacedCompoundDurations() {
        assertEquals(Duration.ofMinutes(150), HumanDurationParser.parse("2h30m"));
        assertEquals(Duration.ofDays(1).plusHours(4).plusSeconds(15), HumanDurationParser.parse("1d 4h 15s"));
        assertEquals(Duration.ofMillis(500), HumanDurationParser.parse("500ms"));
        assertEquals(Duration.ofDays(23), HumanDurationParser.parse("3w2d"));
        assertEquals(Duration.ofMinutes(90), HumanDurationParser.parse("1.5h"));
    }

    @Test
    void parsesIso8601AndNegativeDurations() {
        assertEquals(Duration.ofMinutes(15), HumanDurationParser.parse("PT15M"));
        assertEquals(Duration.ofMinutes(15), HumanDurationParser.parse("pt15m"));
        assertEquals(Duration.ofSeconds(-45), HumanDurationParser.parse("-45s"));
        assertEquals(Duration.ofHours(-2).minusMinutes(30), HumanDurationParser.parse("-2h30m"));
    }

    @Test
    void parsesVerboseAndSubMillisecondUnits() {
        assertEquals(
                Duration.ofDays(2).plusHours(3).plusMinutes(10),
                HumanDurationParser.parse("2 days, 3 hours, 10 minutes")
        );
        assertEquals(Duration.ofNanos(250_000 + 75), HumanDurationParser.parse("250us 75ns"));
        assertEquals(Duration.ofNanos(500_000), HumanDurationParser.parse("500µs"));
    }

    @Test
    void formatsCompactSpacedVerboseAndIso8601() {
        Duration d = Duration.ofDays(1).plusHours(4).plusSeconds(15);

        assertEquals("1d4h15s", HumanDurationParser.formatCompact(d));
        assertEquals("1d 4h 15s", HumanDurationParser.format(d, DurationFormatStyle.SPACED_COMPACT));
        assertEquals("1 day 4 hours 15 seconds", HumanDurationParser.formatVerbose(d));
        assertEquals("PT28H15S", HumanDurationParser.format(d, DurationFormatStyle.ISO_8601));

        assertEquals("0s", HumanDurationParser.formatCompact(Duration.ZERO));
        assertEquals("0 seconds", HumanDurationParser.formatVerbose(Duration.ZERO));
        assertEquals("-2h30m", HumanDurationParser.formatCompact(Duration.ofMinutes(-150)));
    }

    @Test
    void tryParseAndInvalidInputHandling() {
        assertEquals(Optional.of(Duration.ofMillis(500)), HumanDurationParser.tryParse("500ms"));
        assertTrue(HumanDurationParser.tryParse("invalid-duration").isEmpty());
        assertTrue(HumanDurationParser.tryParse("").isEmpty());
        assertTrue(HumanDurationParser.tryParse(null).isEmpty());

        assertThrows(IllegalArgumentException.class, () -> HumanDurationParser.parse("10 lightyears"));
        assertThrows(IllegalArgumentException.class, () -> HumanDurationParser.parse("2h30m trailing"));
        assertThrows(IllegalArgumentException.class, () -> HumanDurationParser.parse("   "));
    }
}
