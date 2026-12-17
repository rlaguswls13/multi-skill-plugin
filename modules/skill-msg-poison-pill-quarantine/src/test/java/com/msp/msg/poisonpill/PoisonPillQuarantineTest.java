package com.msp.msg.poisonpill;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PoisonPillQuarantineTest {

    @Test
    void quarantinesMessageAfterThresholdFailures() {
        var q = new PoisonPillQuarantine<String>(3);
        assertFalse(q.recordFailure("m1", "{bad}", "parse err"));
        assertFalse(q.recordFailure("m1", "{bad}", "parse err"));
        assertTrue(q.recordFailure("m1", "{bad}", "parse err"));
        assertTrue(q.isQuarantined("m1"));
        assertEquals(1, q.listQuarantined().size());
    }

    @Test
    void releasesQuarantinedItemAndResetsCounter() {
        var q = new PoisonPillQuarantine<String>(1);
        assertTrue(q.recordFailure("m2", "payload", "npe"));
        var released = q.release("m2").orElseThrow();
        assertEquals("payload", released.payload());
        assertFalse(q.isQuarantined("m2"));
    }

    @Test
    void resetsCounterOnSuccess() {
        var q = new PoisonPillQuarantine<String>(2);
        assertFalse(q.recordFailure("m3", "p", "transient"));
        q.recordSuccess("m3");
        assertFalse(q.recordFailure("m3", "p", "transient2"));
        assertFalse(q.isQuarantined("m3"));
    }
}
