package com.msp.msg.ssemux;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SseTopicMultiplexerTest {

    @Test
    void deliversFormattedSseFramesToTopicSubscribers() {
        var mux = new SseTopicMultiplexer();
        List<String> c1 = new ArrayList<>();
        List<String> c2 = new ArrayList<>();
        mux.subscribe("prices", "c1", c1::add);
        mux.subscribe("prices", "c2", c2::add);

        assertEquals(2, mux.publish("prices", "tick", "BTC=100000"));
        assertTrue(c1.get(0).contains("event: tick\ndata: BTC=100000\n\n"));
        assertEquals(c1.get(0), c2.get(0));
    }

    @Test
    void broadcastsHeartbeatsAndSupportsUnsubscribe() {
        var mux = new SseTopicMultiplexer();
        List<String> frames = new ArrayList<>();
        mux.subscribe("alerts", "c1", frames::add);
        assertEquals(1, mux.broadcastHeartbeat("ping"));
        assertEquals(": ping\n\n", frames.get(0));

        mux.unsubscribe("alerts", "c1");
        assertEquals(0, mux.publish("alerts", "x", "y"));
    }

    @Test
    void removesFailingSubscriberAutomatically() {
        var mux = new SseTopicMultiplexer();
        mux.subscribe("t", "bad", f -> { throw new RuntimeException("disconnected"); });
        assertEquals(0, mux.publish("t", "ev", "data"));
    }
}
