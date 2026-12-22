package com.msp.time.moon;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * Synodic lunar cycle calculator returning lunar age (days since new moon), illumination fraction,
 * and 8-stage moon phase classification.
 */
public final class MoonPhaseCalculator {

    public static final double SYNODIC_MONTH_DAYS = 29.53058867;
    private static final Instant KNOWN_NEW_MOON = Instant.parse("2000-01-06T18:14:00Z");

    public enum Phase {
        NEW_MOON,
        WAXING_CRESCENT,
        FIRST_QUARTER,
        WAXING_GIBBOUS,
        FULL_MOON,
        WANING_GIBBOUS,
        LAST_QUARTER,
        WANING_CRESCENT
    }

    public record LunarInfo(double ageDays, double cycleFraction, double illumination, Phase phase) {}

    private MoonPhaseCalculator() {}

    public static LunarInfo calculate(Instant instant) {
        Objects.requireNonNull(instant, "instant cannot be null");
        double elapsedDays = Duration.between(KNOWN_NEW_MOON, instant).toSeconds() / 86400.0;
        double age = ((elapsedDays % SYNODIC_MONTH_DAYS) + SYNODIC_MONTH_DAYS) % SYNODIC_MONTH_DAYS;
        double frac = age / SYNODIC_MONTH_DAYS;
        double illumination = 0.5 * (1.0 - Math.cos(2.0 * Math.PI * frac));
        int octant = (int) Math.floor(((frac * 8.0) + 0.5)) % 8;
        Phase phase = Phase.values()[octant];
        return new LunarInfo(age, frac, illumination, phase);
    }

    public static LunarInfo calculate(LocalDate utcDate) {
        Objects.requireNonNull(utcDate, "utcDate cannot be null");
        return calculate(utcDate.atTime(12, 0).toInstant(ZoneOffset.UTC));
    }
}
