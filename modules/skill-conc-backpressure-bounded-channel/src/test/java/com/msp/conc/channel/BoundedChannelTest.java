package com.msp.conc.channel;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class BoundedChannelTest {

    @Test
    void fifoSendReceiveAndCloseDrainsRemainingItemsBeforeEof() throws InterruptedException {
        BoundedChannel<String> ch = new BoundedChannel<>(4);
        assertTrue(ch.send("a"));
        assertTrue(ch.send("b"));
        assertTrue(ch.send("c"));
        ch.close();

        // Further sends fail on closed channel
        assertThrows(ChannelClosedException.class, () -> ch.send("d"));
        assertEquals(ChannelSendResult.CLOSED, ch.trySend("d"));

        // Receivers drain all buffered items before observing Optional.empty()
        assertEquals(Optional.of("a"), ch.receive());
        assertEquals(Optional.of("b"), ch.receive());
        assertEquals(Optional.of("c"), ch.receive());
        assertEquals(Optional.empty(), ch.receive());
        assertTrue(ch.tryReceive().closed());
    }

    @Test
    void overflowPoliciesDropNewestAndDropOldestWorkDeterministically() throws InterruptedException {
        BoundedChannel<String> dropNewest = new BoundedChannel<>(2, OverflowPolicy.DROP_NEWEST);
        assertTrue(dropNewest.send("1"));
        assertTrue(dropNewest.send("2"));
        assertFalse(dropNewest.send("3"));
        assertEquals(ChannelSendResult.DROPPED, dropNewest.trySend("4"));
        assertEquals(List.of("1", "2"), dropNewest.drainRemaining());
        assertEquals(2L, dropNewest.stats().totalDropped());

        BoundedChannel<String> dropOldest = new BoundedChannel<>(2, OverflowPolicy.DROP_OLDEST);
        assertTrue(dropOldest.send("1"));
        assertTrue(dropOldest.send("2"));
        assertTrue(dropOldest.send("3")); // evicts "1"
        assertEquals(ChannelSendResult.SENT, dropOldest.trySend("4")); // evicts "2"
        assertEquals(List.of("3", "4"), dropOldest.drainRemaining());
        assertEquals(2L, dropOldest.stats().totalDropped());
    }

    @Test
    void tryAndTimedOperationsRespectFullAndEmptyTimeouts() throws InterruptedException {
        BoundedChannel<Integer> ch = new BoundedChannel<>(1);
        assertTrue(ch.tryReceive().asOptional().isEmpty());
        assertFalse(ch.tryReceive().closed());

        assertEquals(ChannelSendResult.SENT, ch.trySend(10));
        assertEquals(ChannelSendResult.FULL, ch.trySend(20));
        assertEquals(ChannelSendResult.TIMED_OUT, ch.sendTimeout(20, Duration.ofMillis(20)));

        ChannelReceiveResult<Integer> rec = ch.receiveTimeout(Duration.ofMillis(50));
        assertTrue(rec.present());
        assertEquals(10, rec.value());

        ChannelReceiveResult<Integer> emptyTimeout = ch.receiveTimeout(Duration.ofMillis(20));
        assertFalse(emptyTimeout.present());
        assertFalse(emptyTimeout.closed());
    }

    @Test
    void multiProducerMultiConsumerTransfersAllItemsWithoutLoss() throws InterruptedException {
        int producers = 4;
        int consumers = 4;
        int itemsPerProducer = 250;
        int totalItems = producers * itemsPerProducer;

        BoundedChannel<Integer> ch = new BoundedChannel<>(16);
        Set<Integer> received = ConcurrentHashMap.newKeySet();
        ExecutorService pool = Executors.newFixedThreadPool(producers + consumers);
        CountDownLatch producersDone = new CountDownLatch(producers);
        CountDownLatch consumersDone = new CountDownLatch(consumers);

        for (int p = 0; p < producers; p++) {
            int base = p * itemsPerProducer;
            pool.submit(() -> {
                try {
                    for (int i = 0; i < itemsPerProducer; i++) {
                        ch.send(base + i);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    producersDone.countDown();
                }
            });
        }

        for (int c = 0; c < consumers; c++) {
            pool.submit(() -> {
                try {
                    while (true) {
                        Optional<Integer> item = ch.receive();
                        if (item.isEmpty()) {
                            break;
                        }
                        received.add(item.get());
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    consumersDone.countDown();
                }
            });
        }

        assertTrue(producersDone.await(5, TimeUnit.SECONDS));
        ch.close();
        assertTrue(consumersDone.await(5, TimeUnit.SECONDS));
        pool.shutdownNow();

        assertEquals(totalItems, received.size());
        assertEquals(totalItems, ch.stats().totalSent());
        assertEquals(totalItems, ch.stats().totalReceived());
    }

    @Test
    void closingWakesBlockedSenderWithChannelClosedException() throws InterruptedException {
        BoundedChannel<String> ch = new BoundedChannel<>(1);
        ch.send("fill");

        CountDownLatch senderStarted = new CountDownLatch(1);
        CountDownLatch senderFailed = new CountDownLatch(1);
        AtomicInteger closedExceptions = new AtomicInteger();

        Thread sender = Thread.ofVirtual().start(() -> {
            senderStarted.countDown();
            try {
                ch.send("blocked");
            } catch (ChannelClosedException expected) {
                closedExceptions.incrementAndGet();
                senderFailed.countDown();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        assertTrue(senderStarted.await(2, TimeUnit.SECONDS));
        Thread.sleep(30);
        ch.close();

        assertTrue(senderFailed.await(3, TimeUnit.SECONDS));
        sender.join(2_000);
        assertEquals(1, closedExceptions.get());
        assertThrows(IllegalArgumentException.class, () -> new BoundedChannel<>(0));
    }
}
