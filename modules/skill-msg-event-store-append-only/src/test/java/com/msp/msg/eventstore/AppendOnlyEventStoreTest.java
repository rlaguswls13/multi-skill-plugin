package com.msp.msg.eventstore;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AppendOnlyEventStoreTest {

    @Test
    void appendAndReadStreamAssignsVersionsAndGlobalSequences() {
        Instant fixedTime = Instant.parse("2026-07-01T12:00:00Z");
        AppendOnlyEventStore store = new AppendOnlyEventStore(Clock.fixed(fixedTime, ZoneOffset.UTC));

        List<StoredEvent> appended = store.append("order-1", AppendOnlyEventStore.EXPECTED_VERSION_NEW_STREAM, List.of(
                EventData.of("OrderCreated", "{\"amount\":100}", Map.of("tenant", "kr")),
                EventData.of("OrderPaid", "{\"txId\":\"TX-1\"}")
        ));

        assertEquals(2, appended.size());
        assertEquals(1L, appended.get(0).globalSequence());
        assertEquals(1L, appended.get(0).streamVersion());
        assertEquals("kr", appended.get(0).metadata().get("tenant"));
        assertEquals(fixedTime, appended.get(0).timestamp());
        assertEquals(2L, appended.get(1).globalSequence());
        assertEquals(2L, appended.get(1).streamVersion());

        assertEquals(2L, store.currentStreamVersion("order-1"));
        assertEquals(2L, store.latestGlobalSequence());
        assertEquals(appended, store.readStream("order-1", 1L));
        assertEquals(List.of(appended.get(1)), store.readStream("order-1", 2L));
        assertTrue(store.readStream("order-1", 3L).isEmpty());
        assertTrue(store.readStream("unknown-stream", 1L).isEmpty());
    }

    @Test
    void interleavedStreamsMaintainGlobalOrderAndIndependentStreamVersions() {
        AppendOnlyEventStore store = new AppendOnlyEventStore();

        store.append("order-1", 0, List.of(EventData.of("OrderCreated", "{}")));
        store.append("order-2", 0, List.of(EventData.of("OrderCreated", "{}")));
        store.append("order-1", 1, List.of(EventData.of("OrderShipped", "{}")));

        List<StoredEvent> all = store.readAll(1);
        assertEquals(3, all.size());
        assertEquals(List.of("order-1", "order-2", "order-1"), all.stream().map(StoredEvent::streamId).toList());
        assertEquals(List.of(1L, 2L, 3L), all.stream().map(StoredEvent::globalSequence).toList());
        assertEquals(List.of(1L, 2L), store.readStream("order-1").stream().map(StoredEvent::streamVersion).toList());
        assertEquals(List.of(1L), store.readStream("order-2").stream().map(StoredEvent::streamVersion).toList());
    }

    @Test
    void readAllSupportsFromSequenceAndPaginationLimit() {
        AppendOnlyEventStore store = new AppendOnlyEventStore();
        store.append("s-1", 0, List.of(
                EventData.of("E1", "1"),
                EventData.of("E2", "2"),
                EventData.of("E3", "3"),
                EventData.of("E4", "4"),
                EventData.of("E5", "5")
        ));

        List<StoredEvent> page1 = store.readAll(1, 2);
        List<StoredEvent> page2 = store.readAll(3, 2);
        List<StoredEvent> page3 = store.readAll(5, 2);
        List<StoredEvent> empty = store.readAll(6, 2);

        assertEquals(List.of("E1", "E2"), page1.stream().map(StoredEvent::eventType).toList());
        assertEquals(List.of("E3", "E4"), page2.stream().map(StoredEvent::eventType).toList());
        assertEquals(List.of("E5"), page3.stream().map(StoredEvent::eventType).toList());
        assertTrue(empty.isEmpty());
    }

    @Test
    void optimisticConcurrencyConflictThrowsAndLeavesStoreUnchanged() {
        AppendOnlyEventStore store = new AppendOnlyEventStore();
        store.append("acct-1", 0, List.of(EventData.of("AccountOpened", "{}")));

        OptimisticConcurrencyException ex = assertThrows(OptimisticConcurrencyException.class, () ->
                store.append("acct-1", 0, List.of(EventData.of("Deposited", "{\"amount\":50}")))
        );

        assertEquals("acct-1", ex.streamId());
        assertEquals(0L, ex.expectedVersion());
        assertEquals(1L, ex.actualVersion());
        assertEquals(1L, store.currentStreamVersion("acct-1"));
        assertEquals(1L, store.totalEventCount());
    }

    @Test
    void expectedVersionAnyAndConcurrentAppendsPreserveConsistency() throws Exception {
        AppendOnlyEventStore store = new AppendOnlyEventStore();
        store.append("wallet-1", AppendOnlyEventStore.EXPECTED_VERSION_ANY, List.of(EventData.of("Init", "{}")));
        assertEquals(1L, store.currentStreamVersion("wallet-1"));

        int threads = 8;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                int idx = i;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        store.append("wallet-1", 1L, List.of(EventData.of("Debit", "{\"id\":" + idx + "}")));
                        successes.incrementAndGet();
                    } catch (OptimisticConcurrencyException e) {
                        conflicts.incrementAndGet();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }));
            }
            ready.await();
            start.countDown();
            for (Future<?> f : futures) {
                f.get();
            }
        }

        assertEquals(1, successes.get());
        assertEquals(threads - 1, conflicts.get());
        assertEquals(2L, store.currentStreamVersion("wallet-1"));
    }

    @Test
    void invalidInputsThrowExceptions() {
        AppendOnlyEventStore store = new AppendOnlyEventStore();

        assertThrows(IllegalArgumentException.class, () -> store.append(" ", 0, List.of(EventData.of("A", "{}"))));
        assertThrows(IllegalArgumentException.class, () -> store.append("s1", -2, List.of(EventData.of("A", "{}"))));
        assertThrows(IllegalArgumentException.class, () -> store.append("s1", 0, List.of()));
        assertThrows(NullPointerException.class, () -> store.append("s1", 0, null));
        assertThrows(IllegalArgumentException.class, () -> store.readStream("s1", 0));
        assertThrows(IllegalArgumentException.class, () -> store.readAll(0));
        assertThrows(IllegalArgumentException.class, () -> store.readAll(1, 0));
        assertThrows(IllegalArgumentException.class, () -> EventData.of("", "{}"));
    }
}
