package com.msp.msg.cbr;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.msp.msg.cbr.MessagePredicates.*;
import static org.junit.jupiter.api.Assertions.*;

class ContentBasedMessageRouterTest {

    @Test
    void routesByPriorityOrderInFirstMatchMode() {
        List<String> dispatched = new ArrayList<>();
        ContentBasedMessageRouter router = ContentBasedMessageRouter.builder()
                .mode(RoutingMode.FIRST_MATCH)
                .rule("std-order", 20, "orders.standard", headerEquals("region", "KR"))
                .rule("vip-high-value", 5, "orders.vip",
                        headerEquals("region", "KR").and(payloadGreaterThan("amount", 100_000)))
                .channel("orders.vip", m -> dispatched.add("vip:" + m.messageId()))
                .channel("orders.standard", m -> dispatched.add("std:" + m.messageId()))
                .build();

        RoutableMessage vipMsg = RoutableMessage.builder("m-1")
                .header("region", "KR")
                .field("amount", 250_000)
                .build();

        RoutingResult result = router.route(vipMsg);
        assertTrue(result.routed());
        assertEquals(List.of("orders.vip"), result.matchedChannels());
        assertEquals(List.of("vip-high-value"), result.matchedRuleIds());
        assertFalse(result.usedFallback());
        assertEquals(List.of("vip:m-1"), dispatched);
    }

    @Test
    void multicastsToAllMatchingChannelsInAllMatchModeWithDeduplication() {
        List<String> log = new ArrayList<>();
        ContentBasedMessageRouter router = ContentBasedMessageRouter.builder()
                .mode(RoutingMode.ALL_MATCH)
                .rule("audit-all", 10, "audit.stream", headerPresent("tenant"))
                .rule("fraud-check", 5, "fraud.alerts", payloadGreaterThan("amount", 50_000))
                .rule("audit-vip", 20, "audit.stream", payloadEquals("tier", "GOLD"))
                .channel("fraud.alerts", m -> log.add("fraud:" + m.messageId()))
                .channel("audit.stream", m -> log.add("audit:" + m.messageId()))
                .build();

        RoutableMessage msg = RoutableMessage.builder("m-2")
                .header("tenant", "acme")
                .field("amount", 99_000)
                .field("tier", "GOLD")
                .build();

        RoutingResult res = router.route(msg);
        // Priority order: fraud-check (5) -> audit-all (10) -> audit-vip (20, channel deduplicated)
        assertEquals(List.of("fraud.alerts", "audit.stream"), res.matchedChannels());
        assertEquals(List.of("fraud-check", "audit-all", "audit-vip"), res.matchedRuleIds());
        assertEquals(List.of("fraud:m-2", "audit:m-2"), log);
    }

    @Test
    void routesToDefaultFallbackOrDeadLetterWhenNoRuleMatches() {
        List<String> fallbackLog = new ArrayList<>();
        ContentBasedMessageRouter withDefault = ContentBasedMessageRouter.builder()
                .rule("kr-only", 1, "orders.kr", headerEquals("region", "KR"))
                .defaultChannel("orders.default")
                .channel("orders.default", m -> fallbackLog.add(m.messageId()))
                .build();

        RoutableMessage usMsg = RoutableMessage.builder("m-us").header("region", "US").build();
        RoutingResult r1 = withDefault.route(usMsg);
        assertTrue(r1.usedFallback());
        assertFalse(r1.sentToDeadLetter());
        assertEquals(List.of("orders.default"), r1.matchedChannels());
        assertEquals(List.of("m-us"), fallbackLog);

        List<String> dlqLog = new ArrayList<>();
        ContentBasedMessageRouter withDlq = ContentBasedMessageRouter.builder()
                .rule("kr-only", 1, "orders.kr", headerEquals("region", "KR"))
                .deadLetterChannel("orders.dlq")
                .channel("orders.dlq", m -> dlqLog.add(m.messageId()))
                .build();

        RoutingResult r2 = withDlq.route(usMsg);
        assertFalse(r2.usedFallback());
        assertTrue(r2.sentToDeadLetter());
        assertEquals(List.of("orders.dlq"), r2.matchedChannels());
        assertEquals(List.of("m-us"), dlqLog);
    }

    @Test
    void supportsDynamicRuleAdditionRemovalAndDryRunEvaluate() {
        List<String> hits = new ArrayList<>();
        ContentBasedMessageRouter router = ContentBasedMessageRouter.builder()
                .channel("ch.a", m -> hits.add("a"))
                .channel("ch.b", m -> hits.add("b"))
                .build();

        router.addRule(new RoutingRule("r1", 10, "ch.a", headerMatches("type", "order\\..*")));
        RoutableMessage msg = RoutableMessage.builder("m-3")
                .header("type", "order.created")
                .field("note", "express delivery")
                .build();

        // Dry-run evaluate does NOT invoke channel handler
        RoutingResult dryRun = router.evaluate(msg);
        assertEquals(List.of("ch.a"), dryRun.matchedChannels());
        assertTrue(hits.isEmpty());

        // Add higher-priority rule matching payloadContains
        router.addRule(new RoutingRule("r2", 1, "ch.b", payloadContains("note", "express")));
        assertEquals(List.of("ch.b"), router.route(msg).matchedChannels());
        assertEquals(List.of("b"), hits);

        // Remove r2 -> falls back to r1
        assertTrue(router.removeRule("r2"));
        assertEquals(List.of("ch.a"), router.route(msg).matchedChannels());
        assertEquals(List.of("b", "a"), hits);
    }

    @Test
    void rejectsDuplicateRuleIdsAndInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> ContentBasedMessageRouter.builder()
                .rule("dup", 1, "ch.a", m -> true)
                .rule("dup", 2, "ch.b", m -> true)
                .build());

        assertThrows(IllegalArgumentException.class, () -> RoutableMessage.builder(" ").build());
        assertThrows(IllegalArgumentException.class, () -> new RoutingRule(" ", 1, "ch", m -> true));
        assertThrows(IllegalArgumentException.class, () -> ContentBasedMessageRouter.builder().defaultChannel(" "));
    }
}
