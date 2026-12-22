package com.msp.cloud.readonly;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class ReadOnlyDegradeSwitchTest {

    @Test
    void blocksWritesAndAllowsReadsInReadOnlyMode() {
        var sw = new ReadOnlyDegradeSwitch(Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));
        sw.enterReadOnly("Primary DB failover");

        assertTrue(sw.evaluateHttpMethod("GET").permitted());
        assertTrue(sw.evaluateHttpMethod("head").permitted());
        var post = sw.evaluateHttpMethod("POST");
        assertFalse(post.permitted());
        assertEquals(503, post.httpStatus());
        assertEquals("Primary DB failover", post.reason());
    }

    @Test
    void restoresNormalReadWriteMode() {
        var sw = new ReadOnlyDegradeSwitch(Clock.systemUTC());
        sw.enterReadOnly("Maintenance");
        sw.restoreReadWrite();
        assertFalse(sw.currentState().readOnly());
        assertTrue(sw.evaluateHttpMethod("DELETE").permitted());
    }

    @Test
    void rejectsNullMethod() {
        var sw = new ReadOnlyDegradeSwitch(Clock.systemUTC());
        assertThrows(NullPointerException.class, () -> sw.evaluateHttpMethod(null));
    }
}
