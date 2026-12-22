package com.msp.cloud.spotint;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpotInterruptionHandlerTest {

    @Test
    void executesCheckpointAndDrainHooksInOrderOnce() {
        List<String> order = new ArrayList<>();
        var handler = new SpotInterruptionHandler()
                .registerHook("stop-consumer", () -> order.add("stop"))
                .registerHook("flush-checkpoint", () -> order.add("flush"));

        Instant term = Instant.parse("2026-01-01T00:02:00Z");
        var r1 = handler.onInterruptionNotice(term);
        assertTrue(r1.allSucceeded());
        assertFalse(r1.alreadyHandled());
        assertEquals(List.of("stop", "flush"), order);
        assertTrue(handler.isInterrupted());

        var r2 = handler.onInterruptionNotice(term);
        assertTrue(r2.alreadyHandled());
        assertEquals(2, order.size());
    }

    @Test
    void isolatesFailingHookAndContinuesDraining() {
        List<String> executed = new ArrayList<>();
        var handler = new SpotInterruptionHandler()
                .registerHook("broken", () -> { throw new RuntimeException("io err"); })
                .registerHook("cleanup", () -> executed.add("done"));

        var rep = handler.onInterruptionNotice(Instant.now());
        assertFalse(rep.allSucceeded());
        assertEquals(1, rep.failedHooks().size());
        assertEquals(List.of("cleanup"), rep.succeededHooks());
        assertEquals(List.of("done"), executed);
    }

    @Test
    void rejectsNullHookOrTimestamp() {
        var handler = new SpotInterruptionHandler();
        assertThrows(NullPointerException.class, () -> handler.registerHook("x", null));
        assertThrows(NullPointerException.class, () -> handler.onInterruptionNotice(null));
    }
}
