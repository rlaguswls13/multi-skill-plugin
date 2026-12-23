package com.msp.msg.pubsubbp;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class BackpressurePubSubBrokerTest {

    @Test
    void enforcesDropOldestAndDropNewestPerSubscriber() {
        var broker = new BackpressurePubSubBroker<String>();
        var oldest = broker.subscribe("events", "s1", 2, BackpressurePubSubBroker.DropPolicy.DROP_OLDEST);
        var newest = broker.subscribe("events", "s2", 2, BackpressurePubSubBroker.DropPolicy.DROP_NEWEST);

        broker.publish("events", "m1");
        broker.publish("events", "m2");
        broker.publish("events", "m3");

        assertEquals(1L, oldest.droppedCount());
        assertEquals(Optional.of("m2"), oldest.poll());
        assertEquals(Optional.of("m3"), oldest.poll());

        assertEquals(1L, newest.droppedCount());
        assertEquals(Optional.of("m1"), newest.poll());
        assertEquals(Optional.of("m2"), newest.poll());
    }

    @Test
    void returnsZeroWhenNoSubscribersExist() {
        assertEquals(0, new BackpressurePubSubBroker<String>().publish("empty", "x"));
    }

    @Test
    void rejectsNonPositiveCapacity() {
        assertThrows(IllegalArgumentException.class,
                () -> new BackpressurePubSubBroker<String>().subscribe("t", "s", 0, BackpressurePubSubBroker.DropPolicy.DROP_NEWEST));
    }
}
