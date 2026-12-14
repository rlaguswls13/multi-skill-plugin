package com.msp.time.epochunit;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class EpochUnitDetectorTest {

    @Test
    void detectsAllFourEpochPrecisionsAccurately() {
        long sec = 1_765_000_000L;
        Instant expected = Instant.ofEpochSecond(sec);
        assertEquals(EpochUnitDetector.EpochUnit.SECONDS, EpochUnitDetector.toInstant(sec).unit());
        assertEquals(expected, EpochUnitDetector.toInstant(sec * 1_000L).instant());
        assertEquals(EpochUnitDetector.EpochUnit.MILLISECONDS, EpochUnitDetector.detectUnit(sec * 1_000L));
        assertEquals(expected, EpochUnitDetector.toInstant(sec * 1_000_000L).instant());
        assertEquals(EpochUnitDetector.EpochUnit.MICROSECONDS, EpochUnitDetector.detectUnit(sec * 1_000_000L));
        assertEquals(expected, EpochUnitDetector.toInstant(sec * 1_000_000_000L).instant());
        assertEquals(EpochUnitDetector.EpochUnit.NANOSECONDS, EpochUnitDetector.detectUnit(sec * 1_000_000_000L));
    }

    @Test
    void preservesSubSecondFractions() {
        var res = EpochUnitDetector.toInstant(1_765_000_000_123_456L);
        assertEquals(123_456_000, res.instant().getNano());
    }

    @Test
    void handlesZeroEpoch() {
        var res = EpochUnitDetector.toInstant(0L);
        assertEquals(Instant.EPOCH, res.instant());
    }
}
