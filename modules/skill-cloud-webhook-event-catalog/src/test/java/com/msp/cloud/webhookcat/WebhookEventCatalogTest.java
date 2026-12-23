package com.msp.cloud.webhookcat;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebhookEventCatalogTest {

    @Test
    void matchesWildcardSubscriptionPatterns() {
        var policy = new WebhookEventCatalog.DeliveryPolicy(Duration.ofSeconds(5), 3);
        var catalog = new WebhookEventCatalog()
                .register(new WebhookEventCatalog.EventSchema("order.created", "1.0", Set.of("orderId", "amount"), policy))
                .register(new WebhookEventCatalog.EventSchema("order.paid", "1.0", Set.of("orderId"), policy))
                .register(new WebhookEventCatalog.EventSchema("user.signup", "1.0", Set.of("userId"), policy));

        assertEquals(2, catalog.matchSubscriptionPattern("order.*").size());
        assertEquals(3, catalog.matchSubscriptionPattern("*").size());
        assertEquals(1, catalog.matchSubscriptionPattern("user.signup").size());
    }

    @Test
    void validatesRequiredPayloadFields() {
        var policy = new WebhookEventCatalog.DeliveryPolicy(Duration.ofSeconds(5), 3);
        var catalog = new WebhookEventCatalog()
                .register(new WebhookEventCatalog.EventSchema("order.created", "1.0", Set.of("orderId", "amount"), policy));

        assertTrue(catalog.validatePayload("order.created", Map.of("orderId", "O1", "amount", 100)).isEmpty());
        assertEquals(List.of("Missing required field: amount"),
                catalog.validatePayload("order.created", Map.of("orderId", "O1")));
    }

    @Test
    void reportsUnknownEventType() {
        var catalog = new WebhookEventCatalog();
        assertEquals(List.of("Unknown event type: billing.refund"),
                catalog.validatePayload("billing.refund", Map.of()));
    }
}
