package com.msp.msg.replayrate;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventReplayRateControllerTest {

    @Test
    void capsReplayPerSecondAndResetsNextSecond() {
        var ctrl = new EventReplayRateController(2);
        assertEquals(List.of("a", "b"), ctrl.takeBatch(List.of("a", "b", "c"), 100));
        assertTrue(ctrl.takeBatch(List.of("c"), 500).isEmpty());
        assertEquals(0, ctrl.remainingInCurrentSecond(999));
        assertEquals(List.of("c"), ctrl.takeBatch(List.of("c"), 1_000));
    }

    @Test
    void tracksPartialConsumptionInWindow() {
        var ctrl = new EventReplayRateController(5);
        assertEquals(2, ctrl.takeBatch(List.of(1, 2), 2_000).size());
        assertEquals(3, ctrl.remainingInCurrentSecond(2_100));
    }

    @Test
    void rejectsNonPositiveRate() {
        assertThrows(IllegalArgumentException.class, () -> new EventReplayRateController(0));
    }
}
