package com.msp.time.hlc;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class HybridLogicalClockTest {

    private static Clock mutableClock(AtomicLong millis) {
        return new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return Instant.ofEpochMilli(millis.get());
            }
        };
    }

    @Test
    void monotonicWithinSameMillisecondAndWhenWallClockMovesBackwards() {
        AtomicLong wall = new AtomicLong(1_700_000_000_000L);
        HybridLogicalClock hlc = new HybridLogicalClock("node-a", mutableClock(wall), 60_000L);

        HlcTimestamp t1 = hlc.now();
        HlcTimestamp t2 = hlc.now();
        // Wall clock jumps backwards by 5 seconds (NTP step)
        wall.addAndGet(-5_000L);
        HlcTimestamp t3 = hlc.now();

        assertEquals(0, t1.logicalCounter());
        assertEquals(1, t2.logicalCounter());
        assertEquals(2, t3.logicalCounter());
        assertEquals(t1.physicalTimeMs(), t3.physicalTimeMs());
        assertTrue(t1.compareTo(t2) < 0);
        assertTrue(t2.compareTo(t3) < 0);

        // Wall clock catches up past lastPhysicalMs -> logical resets to 0
        wall.set(1_700_000_000_500L);
        HlcTimestamp t4 = hlc.now();
        assertEquals(1_700_000_000_500L, t4.physicalTimeMs());
        assertEquals(0, t4.logicalCounter());
        assertTrue(t3.compareTo(t4) < 0);
    }

    @Test
    void receiveAdvancesCausallyAcrossNodes() {
        AtomicLong wallA = new AtomicLong(1_700_000_000_000L);
        AtomicLong wallB = new AtomicLong(1_700_000_005_000L); // Node B is 5s ahead

        HybridLogicalClock nodeA = new HybridLogicalClock("node-a", mutableClock(wallA), 60_000L);
        HybridLogicalClock nodeB = new HybridLogicalClock("node-b", mutableClock(wallB), 60_000L);

        HlcTimestamp localA = nodeA.now();
        HlcTimestamp eventB = nodeB.now();
        HlcTimestamp receivedA = nodeA.receive(eventB);

        assertTrue(receivedA.compareTo(localA) > 0);
        assertTrue(receivedA.compareTo(eventB) > 0);
        assertEquals(eventB.physicalTimeMs(), receivedA.physicalTimeMs());
        assertEquals(eventB.logicalCounter() + 1, receivedA.logicalCounter());
    }

    @Test
    void rejectsRemoteTimestampExceedingMaxDrift() {
        AtomicLong wall = new AtomicLong(1_700_000_000_000L);
        HybridLogicalClock hlc = new HybridLogicalClock("node-a", mutableClock(wall), 5_000L);

        HlcTimestamp farFuture = new HlcTimestamp(1_700_000_010_000L, 0, "rogue-node");
        assertThrows(IllegalStateException.class, () -> hlc.receive(farFuture));
    }

    @Test
    void compactHexAndIsoCodecsRoundTripAndPreserveSortOrder() {
        HlcTimestamp t1 = new HlcTimestamp(1_700_000_000_000L, 0, "node-a");
        HlcTimestamp t2 = new HlcTimestamp(1_700_000_000_000L, 1, "node-a");
        HlcTimestamp t3 = new HlcTimestamp(1_700_000_000_000L, 1, "node-b");
        HlcTimestamp t4 = new HlcTimestamp(1_700_000_000_001L, 0, "node-a");

        assertEquals(t1, HlcTimestamp.fromCompactHex(t1.toCompactHex()));
        assertEquals(t2, HlcTimestamp.fromIsoString(t2.toIsoString()));
        assertEquals(t3, HlcTimestamp.fromCompactHex(t3.toCompactHex()));
        assertEquals(t4, HlcTimestamp.fromIsoString(t4.toIsoString()));

        // Lexicographical order of compactHex matches causal total order
        assertTrue(t1.toCompactHex().compareTo(t2.toCompactHex()) < 0);
        assertTrue(t2.toCompactHex().compareTo(t3.toCompactHex()) < 0);
        assertTrue(t3.toCompactHex().compareTo(t4.toCompactHex()) < 0);
    }

    @Test
    void validatesBoundsAndMalformedCodecInputs() {
        assertThrows(IllegalArgumentException.class, () -> new HlcTimestamp(-1, 0, "node-a"));
        assertThrows(IllegalArgumentException.class, () -> new HlcTimestamp(0, 70_000, "node-a"));
        assertThrows(IllegalArgumentException.class, () -> new HlcTimestamp(0, 0, "invalid:node"));
        assertThrows(IllegalArgumentException.class, () -> HlcTimestamp.fromCompactHex("bad-hex"));
        assertThrows(IllegalArgumentException.class, () -> HlcTimestamp.fromIsoString("not-iso|0000|node"));
    }
}
