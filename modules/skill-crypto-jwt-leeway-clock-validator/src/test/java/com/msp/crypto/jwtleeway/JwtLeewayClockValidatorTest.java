package com.msp.crypto.jwtleeway;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class JwtLeewayClockValidatorTest {

    private static final Clock FIXED = Clock.fixed(Instant.ofEpochSecond(1_700_000_000L), ZoneOffset.UTC);

    @Test
    void acceptsClaimsWithinLeeway() {
        var validator = new JwtLeewayClockValidator(FIXED, Duration.ofSeconds(30), Duration.ofMinutes(10), true);
        // exp expired 20s ago (within 30s leeway), nbf 20s in future (within 30s leeway)
        var res = validator.validate(new JwtLeewayClockValidator.TemporalClaims(
                1_700_000_000L - 20, 1_700_000_000L + 20, 1_700_000_000L - 100));
        assertTrue(res.valid());
        assertTrue(res.violations().isEmpty());
    }

    @Test
    void rejectsExpiredNotYetValidAndFutureIat() {
        var validator = new JwtLeewayClockValidator(FIXED, Duration.ofSeconds(10), null, true);
        var res = validator.validate(new JwtLeewayClockValidator.TemporalClaims(
                1_700_000_000L - 15, 1_700_000_000L + 25, 1_700_000_000L + 20));
        assertFalse(res.valid());
        assertEquals(3, res.violations().size());
    }

    @Test
    void enforcesRequiredExpAndMaxAge() {
        var validator = new JwtLeewayClockValidator(FIXED, Duration.ofSeconds(5), Duration.ofSeconds(60), true);
        var res = validator.validate(new JwtLeewayClockValidator.TemporalClaims(null, null, 1_700_000_000L - 120));
        assertFalse(res.valid());
        assertEquals(2, res.violations().size());
    }
}
