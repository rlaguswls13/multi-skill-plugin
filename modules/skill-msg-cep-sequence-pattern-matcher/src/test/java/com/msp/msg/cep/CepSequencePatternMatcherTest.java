package com.msp.msg.cep;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class CepSequencePatternMatcherTest {

    @Test
    void detectsSequenceWithinWindow() {
        var cep = new CepSequencePatternMatcher("LOGIN_FAIL", "ADMIN_ACCESS", "MFA_PASSED", Duration.ofMinutes(5));
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");

        assertTrue(cep.process(new CepSequencePatternMatcher.Event("u1", "LOGIN_FAIL", t0)).isEmpty());
        var match = cep.process(new CepSequencePatternMatcher.Event("u1", "ADMIN_ACCESS", t0.plusSeconds(60)));
        assertTrue(match.isPresent());
        assertEquals("u1", match.get().key());
    }

    @Test
    void cancelsMatchWhenForbiddenEventOccursInBetween() {
        var cep = new CepSequencePatternMatcher("LOGIN_FAIL", "ADMIN_ACCESS", "MFA_PASSED", Duration.ofMinutes(5));
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");

        cep.process(new CepSequencePatternMatcher.Event("u1", "LOGIN_FAIL", t0));
        cep.process(new CepSequencePatternMatcher.Event("u1", "MFA_PASSED", t0.plusSeconds(10)));
        assertTrue(cep.process(new CepSequencePatternMatcher.Event("u1", "ADMIN_ACCESS", t0.plusSeconds(20))).isEmpty());
    }

    @Test
    void expiresStartEventOutsideWindow() {
        var cep = new CepSequencePatternMatcher("A", "B", null, Duration.ofSeconds(30));
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        cep.process(new CepSequencePatternMatcher.Event("k1", "A", t0));
        assertTrue(cep.process(new CepSequencePatternMatcher.Event("k1", "B", t0.plusSeconds(60))).isEmpty());
    }
}
