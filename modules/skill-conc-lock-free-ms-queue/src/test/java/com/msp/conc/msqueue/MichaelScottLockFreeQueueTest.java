package com.msp.conc.msqueue;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class MichaelScottLockFreeQueueTest {

    @Test
    void preservesFifoOrderingAndPeek() {
        var q = new MichaelScottLockFreeQueue<String>();
        assertTrue(q.isEmpty());
        q.enqueue("a");
        q.enqueue("b");
        q.enqueue("c");

        assertEquals(Optional.of("a"), q.peek());
        assertEquals(3, q.size());
        assertEquals(Optional.of("a"), q.dequeue());
        assertEquals(Optional.of("b"), q.dequeue());
        assertEquals(Optional.of("c"), q.dequeue());
        assertEquals(Optional.empty(), q.dequeue());
        assertTrue(q.isEmpty());
    }

    @Test
    void supportsConcurrentProducersAndConsumers() throws Exception {
        var q = new MichaelScottLockFreeQueue<Integer>();
        int perThread = 250;
        int producers = 4;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger consumedSum = new AtomicInteger(0);
        AtomicInteger consumedCount = new AtomicInteger(0);

        for (int p = 0; p < producers; p++) {
            pool.submit(() -> {
                try {
                    start.await();
                    for (int i = 1; i <= perThread; i++) {
                        q.enqueue(i);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));

        Optional<Integer> item;
        while ((item = q.dequeue()).isPresent()) {
            consumedSum.addAndGet(item.get());
            consumedCount.incrementAndGet();
        }
        assertEquals(producers * perThread, consumedCount.get());
        assertEquals(producers * (perThread * (perThread + 1) / 2), consumedSum.get());
    }

    @Test
    void rejectsNullItem() {
        var q = new MichaelScottLockFreeQueue<String>();
        assertThrows(NullPointerException.class, () -> q.enqueue(null));
    }
}
