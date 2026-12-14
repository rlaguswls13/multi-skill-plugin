package com.msp.sql.outbox;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OutboxDispatcherTest {

    private static final Clock FIXED = Clock.fixed(Instant.parse("2026-12-15T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void publishesPendingRecordsInBatchOrder() {
        var dispatcher = new OutboxDispatcher(3, FIXED);
        dispatcher.enqueue("e1", "Order", "1", "OrderCreated", "{}");
        dispatcher.enqueue("e2", "Order", "2", "OrderCreated", "{}");

        List<String> sent = new ArrayList<>();
        var summary = dispatcher.dispatchBatch(10, r -> sent.add(r.id()));

        assertEquals(2, summary.published());
        assertEquals(List.of("e1", "e2"), sent);
        assertEquals(OutboxDispatcher.Status.PUBLISHED, dispatcher.find("e1").status());
    }

    @Test
    void respectsBatchSizeLimit() {
        var dispatcher = new OutboxDispatcher(3, FIXED);
        dispatcher.enqueue("e1", "Order", "1", "Created", "{}");
        dispatcher.enqueue("e2", "Order", "2", "Created", "{}");
        dispatcher.enqueue("e3", "Order", "3", "Created", "{}");

        var s1 = dispatcher.dispatchBatch(2, r -> {});
        assertEquals(2, s1.processed());
        assertEquals(1, dispatcher.byStatus(OutboxDispatcher.Status.PENDING).size());
    }

    @Test
    void retriesFailedRecordAndDeadLettersAfterMaxAttempts() {
        var dispatcher = new OutboxDispatcher(2, FIXED);
        dispatcher.enqueue("e1", "Payment", "9", "Charged", "{}");

        var s1 = dispatcher.dispatchBatch(5, r -> { throw new RuntimeException("broker down"); });
        assertEquals(1, s1.failed());
        assertEquals(OutboxDispatcher.Status.FAILED, dispatcher.find("e1").status());

        var s2 = dispatcher.dispatchBatch(5, r -> { throw new RuntimeException("still down"); });
        assertEquals(1, s2.deadLettered());
        assertEquals(OutboxDispatcher.Status.DEAD_LETTER, dispatcher.find("e1").status());
        assertEquals("still down", dispatcher.find("e1").lastError());
    }

    @Test
    void skipsDeadLetteredAndAlreadyPublishedRecords() {
        var dispatcher = new OutboxDispatcher(1, FIXED);
        dispatcher.enqueue("ok", "A", "1", "T", "{}");
        dispatcher.enqueue("bad", "A", "2", "T", "{}");

        dispatcher.dispatchBatch(10, r -> {
            if ("bad".equals(r.id())) throw new RuntimeException("boom");
        });
        var second = dispatcher.dispatchBatch(10, r -> {});
        assertEquals(0, second.processed());
    }

    @Test
    void rejectsInvalidMaxAttempts() {
        assertThrows(IllegalArgumentException.class, () -> new OutboxDispatcher(0, FIXED));
    }
}
