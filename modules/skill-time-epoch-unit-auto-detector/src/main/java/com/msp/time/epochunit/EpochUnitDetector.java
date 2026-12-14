package com.msp.time.epochunit;

import java.time.Instant;

/**
 * Automatically detects whether a numeric Unix epoch timestamp is expressed in
 * seconds, milliseconds, microseconds, or nanoseconds and converts it to {@link Instant}.
 */
public final class EpochUnitDetector {

    public enum EpochUnit { SECONDS, MILLISECONDS, MICROSECONDS, NANOSECONDS }

    public record DetectedEpoch(EpochUnit unit, Instant instant) {}

    private EpochUnitDetector() {}

    public static EpochUnit detectUnit(long rawTimestamp) {
        long abs = Math.abs(rawTimestamp);
        if (abs < 100_000_000_000L) return EpochUnit.SECONDS;
        if (abs < 100_000_000_000_000L) return EpochUnit.MILLISECONDS;
        if (abs < 100_000_000_000_000_000L) return EpochUnit.MICROSECONDS;
        return EpochUnit.NANOSECONDS;
    }

    public static DetectedEpoch toInstant(long rawTimestamp) {
        EpochUnit unit = detectUnit(rawTimestamp);
        Instant instant = switch (unit) {
            case SECONDS -> Instant.ofEpochSecond(rawTimestamp);
            case MILLISECONDS -> Instant.ofEpochMilli(rawTimestamp);
            case MICROSECONDS -> Instant.ofEpochSecond(
                    Math.floorDiv(rawTimestamp, 1_000_000L),
                    Math.floorMod(rawTimestamp, 1_000_000L) * 1_000L);
            case NANOSECONDS -> Instant.ofEpochSecond(
                    Math.floorDiv(rawTimestamp, 1_000_000_000L),
                    Math.floorMod(rawTimestamp, 1_000_000_000L));
        };
        return new DetectedEpoch(unit, instant);
    }
}
