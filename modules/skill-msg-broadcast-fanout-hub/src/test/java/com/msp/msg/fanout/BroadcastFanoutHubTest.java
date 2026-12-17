package com.msp.msg.fanout;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BroadcastFanoutHubTest {

    @Test
    void deliversToAllSubscribersAndIsolatesFailures() {
        var hub = new BroadcastFanoutHub<String>();
        List<String> received = new ArrayList<>();
        hub.subscribe("s1", m -> received.add("s1:" + m));
        hub.subscribe("bad", m -> { throw new IllegalStateException("boom"); });
        hub.subscribe("s2", m -> received.add("s2:" + m));

        var report = hub.broadcast("evt");
        assertEquals(2, report.deliveredCount());
        assertFalse(report.allSucceeded());
        assertTrue(report.failures().containsKey("bad"));
        assertEquals(List.of("s1:evt", "s2:evt"), received);
    }

    @Test
    void supportsUnsubscribe() {
        var hub = new BroadcastFanoutHub<String>();
        hub.subscribe("a", m -> {});
        assertTrue(hub.unsubscribe("a"));
        assertEquals(0, hub.subscriberCount());
    }

    @Test
    void rejectsBlankSubscriberId() {
        var hub = new BroadcastFanoutHub<String>();
        assertThrows(IllegalArgumentException.class, () -> hub.subscribe(" ", m -> {}));
    }
}
