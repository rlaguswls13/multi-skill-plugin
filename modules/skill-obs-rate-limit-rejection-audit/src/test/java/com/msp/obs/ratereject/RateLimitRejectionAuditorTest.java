package com.msp.obs.ratereject;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitRejectionAuditorTest {

    @Test
    void aggregatesAndRanksTopRejections() {
        var aud = new RateLimitRejectionAuditor();
        aud.record("t1", "/api/a", "BURST");
        aud.record("t2", "/api/b", "QUOTA");
        aud.record("t2", "/api/b", "QUOTA");
        aud.record("t2", "/api/b", "QUOTA");
        assertEquals(4L, aud.totalRejections());
        var top = aud.topRejections(1);
        assertEquals(1, top.size());
        assertEquals("t2", top.get(0).tenant());
        assertEquals(3L, top.get(0).count());
    }

    @Test
    void resetClearsAllState() {
        var aud = new RateLimitRejectionAuditor();
        aud.record("t1", "/x", "BURST");
        aud.reset();
        assertEquals(0L, aud.totalRejections());
        assertTrue(aud.topRejections(5).isEmpty());
    }

    @Test
    void handlesNonPositiveLimit() {
        var aud = new RateLimitRejectionAuditor();
        aud.record("t1", "/x", "BURST");
        assertTrue(aud.topRejections(0).isEmpty());
    }
}
