package com.msp.msg.procmanager;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ProcessManagerEngineTest {

    @Test
    void routesEventsUpdatesStateEmitsCommandsAndArchivesOnComplete() {
        var pm = new ProcessManagerEngine<String, String, String>((state, event) -> switch (event) {
            case "PAID" -> new ProcessManagerEngine.TransitionResult<>("SHIPPING", List.of("SHIP_ORDER"), false);
            case "DELIVERED" -> new ProcessManagerEngine.TransitionResult<>("DONE", List.of("SEND_RECEIPT"), true);
            default -> new ProcessManagerEngine.TransitionResult<>(state, List.of(), false);
        });

        pm.start("ord-1", "NEW");
        assertEquals(List.of("SHIP_ORDER"), pm.handleEvent("ord-1", "PAID"));
        assertEquals(Optional.of("SHIPPING"), pm.activeState("ord-1"));

        assertEquals(List.of("SEND_RECEIPT"), pm.handleEvent("ord-1", "DELIVERED"));
        assertTrue(pm.activeState("ord-1").isEmpty());
        assertEquals(Optional.of("DONE"), pm.completedState("ord-1"));
    }

    @Test
    void rejectsEventForUnknownProcess() {
        var pm = new ProcessManagerEngine<String, String, String>((s, e) -> new ProcessManagerEngine.TransitionResult<>(s, List.of(), false));
        assertThrows(IllegalStateException.class, () -> pm.handleEvent("missing", "EV"));
    }

    @Test
    void supportsMultipleIndependentCorrelations() {
        var pm = new ProcessManagerEngine<Integer, Integer, Integer>((s, e) -> new ProcessManagerEngine.TransitionResult<>(s + e, List.of(s + e), false));
        pm.start("a", 1);
        pm.start("b", 10);
        pm.handleEvent("a", 5);
        pm.handleEvent("b", 20);
        assertEquals(Optional.of(6), pm.activeState("a"));
        assertEquals(Optional.of(30), pm.activeState("b"));
    }
}
