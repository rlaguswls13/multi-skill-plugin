package com.msp.msg.topicrouter;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TopicWildcardRouterTest {

    @Test
    void exactTopicMatching() {
        assertTrue(TopicWildcardRouter.matches("orders.kr.created", "orders.kr.created"));
        assertFalse(TopicWildcardRouter.matches("orders.kr.created", "orders.us.created"));
        assertFalse(TopicWildcardRouter.matches("orders.kr.created", "orders.kr"));
    }

    @Test
    void singleSegmentWildcardStar() {
        assertTrue(TopicWildcardRouter.matches("orders.*.created", "orders.kr.created"));
        assertTrue(TopicWildcardRouter.matches("*.kr.*", "orders.kr.paid"));
        assertFalse(TopicWildcardRouter.matches("orders.*.created", "orders.created"));
        assertFalse(TopicWildcardRouter.matches("orders.*.created", "orders.kr.seoul.created"));
    }

    @Test
    void multiSegmentWildcardHash() {
        // '#' matches zero, one, or many segments
        assertTrue(TopicWildcardRouter.matches("payments.#", "payments"));
        assertTrue(TopicWildcardRouter.matches("payments.#", "payments.card"));
        assertTrue(TopicWildcardRouter.matches("payments.#", "payments.card.visa.captured"));
        assertTrue(TopicWildcardRouter.matches("#", "a.b.c"));
        assertTrue(TopicWildcardRouter.matches("orders.#.completed", "orders.completed"));
        assertTrue(TopicWildcardRouter.matches("orders.#.completed", "orders.kr.vip.completed"));
        assertFalse(TopicWildcardRouter.matches("payments.#", "orders.card"));
    }

    @Test
    void combinedStarAndHashWildcards() {
        assertTrue(TopicWildcardRouter.matches("orders.*.#.failed", "orders.kr.failed"));
        assertTrue(TopicWildcardRouter.matches("orders.*.#.failed", "orders.us.retry.3.failed"));
        assertFalse(TopicWildcardRouter.matches("orders.*.#.failed", "orders.failed"));
    }

    @Test
    void publishDispatchesToAllMatchingSubscribersAndRespectsUnsubscribe() {
        TopicWildcardRouter<String> router = new TopicWildcardRouter<>();
        List<String> received = new ArrayList<>();

        String subAll = router.subscribe("orders.#", m -> received.add("all:" + m.topic() + "=" + m.payload()));
        router.subscribe("orders.*.created", m -> received.add("created:" + m.payload()));
        router.subscribe("payments.#", m -> received.add("payments:" + m.payload()));

        int count = router.publish("orders.kr.created", "ORD-1");
        assertEquals(2, count);
        assertEquals(List.of("all:orders.kr.created=ORD-1", "created:ORD-1"), received);

        assertTrue(router.unsubscribe(subAll));
        assertEquals(2, router.subscriptionCount());

        received.clear();
        int afterUnsub = router.publish("orders.kr.created", "ORD-2");
        assertEquals(1, afterUnsub);
        assertEquals(List.of("created:ORD-2"), received);
    }

    @Test
    void supportsCustomSlashDelimiterLikeMqtt() {
        TopicWildcardRouter<Integer> mqttRouter = new TopicWildcardRouter<>('/');
        List<Integer> temps = new ArrayList<>();
        mqttRouter.subscribe("sensors/+/temp/#", m -> temps.add(m.payload())); // '+' is literal, '*' is single-seg
        mqttRouter.subscribe("sensors/*/temp/#", m -> temps.add(m.payload()));

        int dispatched = mqttRouter.publish("sensors/room1/temp/celsius", 24);
        assertEquals(1, dispatched);
        assertEquals(List.of(24), temps);
    }

    @Test
    void rejectsInvalidPatternsAndTopics() {
        assertThrows(IllegalArgumentException.class, () -> new TopicPattern(""));
        assertThrows(IllegalArgumentException.class, () -> new TopicPattern("orders..created"));
        assertThrows(IllegalArgumentException.class, () -> new TopicPattern(".orders"));
        assertThrows(IllegalArgumentException.class,
                () -> TopicWildcardRouter.matches("orders.#", "orders.*.created"));
    }
}
