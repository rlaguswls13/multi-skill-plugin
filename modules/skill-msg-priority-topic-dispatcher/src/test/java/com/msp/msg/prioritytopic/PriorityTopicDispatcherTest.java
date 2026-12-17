package com.msp.msg.prioritytopic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PriorityTopicDispatcherTest {

    @Test
    void dispatchesHigherPriorityFirstAndPreservesFifoOnTies() {
        var dispatcher = new PriorityTopicDispatcher<String>();
        dispatcher.publish("alerts", 1, "low-1");
        dispatcher.publish("alerts", 10, "high-1");
        dispatcher.publish("alerts", 10, "high-2");
        dispatcher.publish("alerts", 5, "mid-1");

        List<String> order = new ArrayList<>();
        assertEquals(4, dispatcher.drainTopic("alerts", 10, m -> order.add(m.payload())));
        assertEquals(List.of("high-1", "high-2", "mid-1", "low-1"), order);
    }

    @Test
    void isolatesSeparateTopics() {
        var dispatcher = new PriorityTopicDispatcher<String>();
        dispatcher.publish("t1", 1, "a");
        dispatcher.publish("t2", 1, "b");
        assertEquals(1, dispatcher.pendingCount("t1"));
        assertEquals("a", dispatcher.poll("t1").orElseThrow().payload());
        assertEquals(1, dispatcher.pendingCount("t2"));
    }

    @Test
    void rejectsBlankTopicOrNonPositiveMaxCount() {
        var dispatcher = new PriorityTopicDispatcher<String>();
        assertThrows(IllegalArgumentException.class, () -> dispatcher.publish(" ", 1, "x"));
        assertThrows(IllegalArgumentException.class, () -> dispatcher.drainTopic("t", 0, m -> {}));
    }
}
