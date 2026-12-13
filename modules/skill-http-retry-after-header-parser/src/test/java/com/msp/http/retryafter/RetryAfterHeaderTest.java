package com.msp.http.retryafter;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.*;

class RetryAfterHeaderTest {

    @Test
    void parseAndBuildDelaySeconds() {
        RetryAfterHeader parsed = RetryAfterHeader.parse(" 120 ");
        assertEquals(RetryAfterFormat.DELAY_SECONDS, parsed.format());
        assertEquals(OptionalLong.of(120L), parsed.delaySeconds());
        assertEquals(Optional.empty(), parsed.retryAt());
        assertEquals("120", parsed.toHeaderValue());

        RetryAfterHeader zero = RetryAfterHeader.ofDelay(Duration.ZERO);
        assertEquals("0", zero.toHeaderValue());
        assertEquals(Duration.ZERO, zero.computeWaitDuration(Clock.systemUTC()));
    }

    @Test
    void parseAndBuildImfFixdateHttpDate() {
        String header = "Wed, 21 Oct 2015 07:28:00 GMT";
        RetryAfterHeader parsed = RetryAfterHeader.parse(header);

        assertEquals(RetryAfterFormat.HTTP_DATE, parsed.format());
        assertEquals(OptionalLong.empty(), parsed.delaySeconds());
        assertEquals(Optional.of(Instant.parse("2015-10-21T07:28:00Z")), parsed.retryAt());
        assertEquals(header, parsed.toHeaderValue());

        RetryAfterHeader built = RetryAfterHeader.ofHttpDate(Instant.parse("2015-10-21T07:28:00.999Z"));
        assertEquals(parsed, built);
    }

    @Test
    void computeWaitDurationWithInjectableClock() {
        Instant now = Instant.parse("2026-06-01T12:00:00Z");
        Clock fixedClock = Clock.fixed(now, ZoneOffset.UTC);

        RetryAfterHeader dateHeader = RetryAfterHeader.parse("Mon, 01 Jun 2026 12:02:30 GMT");
        assertEquals(Duration.ofSeconds(150), dateHeader.computeWaitDuration(fixedClock));
        assertEquals(Instant.parse("2026-06-01T12:02:30Z"), dateHeader.nextRetryInstant(fixedClock));

        RetryAfterHeader delayHeader = RetryAfterHeader.ofDelaySeconds(45);
        assertEquals(Duration.ofSeconds(45), delayHeader.computeWaitDuration(fixedClock));
        assertEquals(Instant.parse("2026-06-01T12:00:45Z"), delayHeader.nextRetryInstant(fixedClock));
    }

    @Test
    void pastHttpDateClampsToZeroWait() {
        Instant now = Instant.parse("2026-06-01T12:05:00Z");
        Clock fixedClock = Clock.fixed(now, ZoneOffset.UTC);

        RetryAfterHeader pastHeader = RetryAfterHeader.parse("Mon, 01 Jun 2026 12:00:00 GMT");
        assertEquals(Duration.ZERO, pastHeader.computeWaitDuration(fixedClock));
        assertEquals(now, pastHeader.nextRetryInstant(fixedClock));
    }

    @Test
    void maxWaitClampingAppliesToBothFormats() {
        Instant now = Instant.parse("2026-06-01T12:00:00Z");
        Clock fixedClock = Clock.fixed(now, ZoneOffset.UTC);
        Duration cap = Duration.ofSeconds(60);

        RetryAfterHeader hugeDelay = RetryAfterHeader.ofDelaySeconds(3600);
        assertEquals(cap, hugeDelay.computeWaitDuration(fixedClock, cap));
        assertEquals(now.plusSeconds(60), hugeDelay.nextRetryInstant(fixedClock, cap));

        RetryAfterHeader farDate = RetryAfterHeader.ofHttpDate(now.plusSeconds(600));
        assertEquals(cap, farDate.computeWaitDuration(fixedClock, cap));
        assertEquals(Duration.ofSeconds(600), farDate.computeWaitDuration(fixedClock));
    }

    @Test
    void supportsObsoleteAsctimeAndRfc850Formats() {
        RetryAfterHeader asctime = RetryAfterHeader.parse("Sun Nov  6 08:49:37 1994");
        assertEquals(RetryAfterFormat.HTTP_DATE, asctime.format());
        assertEquals(Instant.parse("1994-11-06T08:49:37Z"), asctime.retryAt().orElseThrow());

        RetryAfterHeader rfc850 = RetryAfterHeader.parse("Sunday, 06-Nov-94 08:49:37 GMT");
        assertEquals(RetryAfterFormat.HTTP_DATE, rfc850.format());
        assertTrue(rfc850.retryAt().isPresent());
    }

    @Test
    void rejectsInvalidInputsAndCrlfInjection() {
        assertFalse(RetryAfterHeader.isValid(null));
        assertFalse(RetryAfterHeader.isValid(""));
        assertFalse(RetryAfterHeader.isValid("   "));
        assertFalse(RetryAfterHeader.isValid("-10"));
        assertFalse(RetryAfterHeader.isValid("12.5"));
        assertFalse(RetryAfterHeader.isValid("120\r\nX-Injected: true"));
        assertFalse(RetryAfterHeader.isValid("not-a-date"));

        assertThrows(IllegalArgumentException.class, () -> RetryAfterHeader.ofDelaySeconds(-1));
        assertThrows(IllegalArgumentException.class, () -> RetryAfterHeader.ofDelay(Duration.ofSeconds(-5)));
        assertThrows(IllegalArgumentException.class, () ->
                RetryAfterHeader.ofDelaySeconds(10).computeWaitDuration(Instant.EPOCH, Duration.ofSeconds(-1)));
    }
}
