package com.msp.msg.cronevt;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CronEventTriggerBridgeTest {

    @Test
    void firesOncePerSlotAndAdvances() {
        var bridge = new CronEventTriggerBridge()
                .register(new CronEventTriggerBridge.ScheduleRule("cleanup", 60, "{}"));
        List<CronEventTriggerBridge.TriggeredEvent> out = new ArrayList<>();
        bridge.tick(Instant.ofEpochSecond(65), out::add);
        bridge.tick(Instant.ofEpochSecond(90), out::add);
        bridge.tick(Instant.ofEpochSecond(120), out::add);
        assertEquals(2, out.size());
        assertEquals(60L, out.get(0).slotEpochSecond());
        assertEquals(120L, out.get(1).slotEpochSecond());
    }

    @Test
    void handlesMultipleRulesIndependently() {
        var bridge = new CronEventTriggerBridge()
                .register(new CronEventTriggerBridge.ScheduleRule("fast", 10, "a"))
                .register(new CronEventTriggerBridge.ScheduleRule("slow", 60, "b"));
        assertEquals(2, bridge.tick(Instant.ofEpochSecond(60), e -> {}).size());
        assertEquals(1, bridge.tick(Instant.ofEpochSecond(70), e -> {}).size());
    }

    @Test
    void rejectsNonPositiveInterval() {
        assertThrows(IllegalArgumentException.class,
                () -> new CronEventTriggerBridge.ScheduleRule("bad", 0, "{}"));
        assertTrue(new CronEventTriggerBridge().tick(Instant.EPOCH, e -> {}).isEmpty());
    }
}
