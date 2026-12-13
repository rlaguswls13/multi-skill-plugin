package com.msp.msg.upcaster;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EventUpcasterChainTest {

    @Test
    void chainsMultiStepOneToOneUpcastersV1ToV3() {
        EventUpcasterChain chain = EventUpcasterChain.builder()
                .registerOneToOne("OrderCreated", 1, 2, e ->
                        e.withVersion(2, e.payload() + ",currency=KRW").withMetadata("migratedV2", "true"))
                .registerOneToOne("OrderCreated", 2, 3, e ->
                        e.withVersion(3, e.payload() + ",taxIncluded=true").withMetadata("migratedV3", "true"))
                .build();

        VersionedEvent v1 = VersionedEvent.of("OrderCreated", 1, "amount=10000");
        List<VersionedEvent> result = chain.upcast(v1);

        assertEquals(1, result.size());
        VersionedEvent v3 = result.get(0);
        assertEquals("OrderCreated", v3.eventType());
        assertEquals(3, v3.schemaVersion());
        assertEquals("amount=10000,currency=KRW,taxIncluded=true", v3.payload());
        assertEquals(Map.of("migratedV2", "true", "migratedV3", "true"), v3.metadata());
        assertEquals(3, chain.latestVersion("OrderCreated"));
    }

    @Test
    void supportsOneToManySplitAndContinuesUpcastingEmittedEvents() {
        EventUpcasterChain chain = EventUpcasterChain.builder()
                .registerOneToMany("BulkOrderPlaced", 1, 2, e -> {
                    String[] items = e.payload().split(",");
                    return List.of(
                            VersionedEvent.of("OrderItemAdded", 1, items[0]),
                            VersionedEvent.of("OrderItemAdded", 1, items[1])
                    );
                })
                .registerOneToOne("OrderItemAdded", 1, 2, e ->
                        e.withVersion(2, "sku:" + e.payload()))
                .build();

        List<VersionedEvent> result = chain.upcast(VersionedEvent.of("BulkOrderPlaced", 1, "A1,B2"));

        assertEquals(2, result.size());
        assertEquals(VersionedEvent.of("OrderItemAdded", 2, "sku:A1"), result.get(0));
        assertEquals(VersionedEvent.of("OrderItemAdded", 2, "sku:B2"), result.get(1));
    }

    @Test
    void supportsOneToZeroDropAndPreservesOtherEventsInStream() {
        EventUpcasterChain chain = EventUpcasterChain.builder()
                .registerDrop("LegacyDebugPing", 1, 2)
                .registerOneToOne("UserSignedUp", 1, 2, e -> e.withVersion(2, e.payload() + ",verified=false"))
                .build();

        List<VersionedEvent> stream = List.of(
                VersionedEvent.of("LegacyDebugPing", 1, "ping"),
                VersionedEvent.of("UserSignedUp", 1, "user=alice"),
                VersionedEvent.of("UnregisteredEvent", 1, "raw")
        );

        List<VersionedEvent> upcasted = chain.upcastAll(stream);
        assertEquals(2, upcasted.size());
        assertEquals(VersionedEvent.of("UserSignedUp", 2, "user=alice,verified=false"), upcasted.get(0));
        assertEquals(VersionedEvent.of("UnregisteredEvent", 1, "raw"), upcasted.get(1));
    }

    @Test
    void detectsCrossTypeCycleAndSameTypeNonAdvancingVersion() {
        assertThrows(UpcasterChainException.class, () -> EventUpcasterChain.builder()
                .registerOneToOne("OrderCreated", 2, 2, e -> e));

        EventUpcasterChain.Builder cyclic = EventUpcasterChain.builder()
                .register(EventUpcaster.of("EventA", 1, "EventB", 1,
                        e -> List.of(e.withTypeAndVersion("EventB", 1, e.payload()))))
                .register(EventUpcaster.of("EventB", 1, "EventA", 1,
                        e -> List.of(e.withTypeAndVersion("EventA", 1, e.payload()))));

        UpcasterChainException ex = assertThrows(UpcasterChainException.class, cyclic::build);
        assertTrue(ex.getMessage().contains("Cycle detected"));
    }

    @Test
    void detectsSchemaVersionGapAtBuildTimeAndDuplicateRegistration() {
        EventUpcasterChain.Builder gapped = EventUpcasterChain.builder()
                .registerOneToOne("InvoiceIssued", 1, 2, e -> e.withVersion(2, e.payload()))
                .registerOneToOne("InvoiceIssued", 3, 4, e -> e.withVersion(4, e.payload()));

        UpcasterChainException gapEx = assertThrows(UpcasterChainException.class, gapped::build);
        assertTrue(gapEx.getMessage().contains("gap"));

        assertThrows(UpcasterChainException.class, () -> EventUpcasterChain.builder()
                .registerOneToOne("InvoiceIssued", 1, 2, e -> e.withVersion(2, e.payload()))
                .registerOneToOne("InvoiceIssued", 1, 3, e -> e.withVersion(3, e.payload())));
    }

    @Test
    void upcastToTargetVersionStopsEarlyAndRejectsDowngradeOrMissingStep() {
        EventUpcasterChain chain = EventUpcasterChain.builder()
                .registerOneToOne("PaymentCaptured", 1, 2, e -> e.withVersion(2, e.payload() + ":v2"))
                .registerOneToOne("PaymentCaptured", 2, 3, e -> e.withVersion(3, e.payload() + ":v3"))
                .build();

        VersionedEvent v1 = VersionedEvent.of("PaymentCaptured", 1, "tx-1");
        List<VersionedEvent> v2List = chain.upcastTo(v1, 2);
        assertEquals(1, v2List.size());
        assertEquals(2, v2List.get(0).schemaVersion());
        assertEquals("tx-1:v2", v2List.get(0).payload());

        assertThrows(UpcasterChainException.class, () -> chain.upcastTo(v2List.get(0), 1));
        assertThrows(UpcasterChainException.class, () -> chain.upcastTo(v1, 4));
    }
}
