package com.msp.time.logicalclock;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LamportVectorClockTest {

    @Test
    void advancesLamportClockOnLocalAndRemoteEvents() {
        var c = new LamportVectorClock.LamportClock();
        assertEquals(1, c.tick());
        assertEquals(11, c.receive(10));
        assertEquals(12, c.receive(5));
    }

    @Test
    void comparesVectorClocksForCausalityAndConcurrency() {
        var v1 = LamportVectorClock.VectorClock.empty().increment("A");
        var v2 = v1.increment("A");
        var v3 = v1.increment("B");

        assertEquals(LamportVectorClock.Relation.BEFORE, v1.compareTo(v2));
        assertEquals(LamportVectorClock.Relation.AFTER, v2.compareTo(v1));
        assertEquals(LamportVectorClock.Relation.CONCURRENT, v2.compareTo(v3));

        var merged = v2.merge(v3);
        assertEquals(LamportVectorClock.Relation.AFTER, merged.compareTo(v2));
        assertEquals(LamportVectorClock.Relation.AFTER, merged.compareTo(v3));
    }

    @Test
    void detectsEqualVectorClocks() {
        var a = LamportVectorClock.VectorClock.empty().increment("N1");
        var b = LamportVectorClock.VectorClock.empty().increment("N1");
        assertEquals(LamportVectorClock.Relation.EQUAL, a.compareTo(b));
    }
}
