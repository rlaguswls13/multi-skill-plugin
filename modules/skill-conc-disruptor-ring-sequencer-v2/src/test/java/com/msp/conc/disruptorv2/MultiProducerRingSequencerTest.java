package com.msp.conc.disruptorv2;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class MultiProducerRingSequencerTest {

    @Test
    void outOfOrderPublicationDoesNotExposeUnpublishedGaps() {
        MultiProducerRingSequencer<String> ring = new MultiProducerRingSequencer<>(8);
        Sequence consumer = ring.newConsumerSequence();

        long s0 = ring.next();
        long s1 = ring.next();
        long s2 = ring.next();
        assertEquals(0L, s0);
        assertEquals(1L, s1);
        assertEquals(2L, s2);

        // Publish s0 and s2 while s1 is still in-flight
        ring.set(s0, "e0");
        ring.publish(s0);
        ring.set(s2, "e2");
        ring.publish(s2);

        // Highest contiguous published sequence starting at 0 must stop at 0 (before unpublished gap 1)
        assertEquals(0L, ring.getHighestPublishedSequence(0L, ring.cursor()));
        assertTrue(ring.isAvailable(0L));
        assertFalse(ring.isAvailable(1L));
        assertTrue(ring.isAvailable(2L));

        // Once s1 is published, contiguous range jumps to 2
        ring.set(s1, "e1");
        ring.publish(s1);
        assertEquals(2L, ring.getHighestPublishedSequence(0L, ring.cursor()));
        assertEquals("e1", ring.get(1L));
        consumer.setRelease(2L);
        assertEquals(8L, ring.remainingCapacity());
    }

    @Test
    void gatingSequencePreventsProducerOverwriteAndSupportsTryNext() {
        MultiProducerRingSequencer<Integer> ring = new MultiProducerRingSequencer<>(4);
        Sequence consumer = ring.newConsumerSequence();

        for (int i = 0; i < 4; i++) {
            long seq = ring.tryNext().orElseThrow();
            ring.set(seq, i);
            ring.publish(seq);
        }
        // Ring is full -> tryNext returns empty
        assertTrue(ring.tryNext().isEmpty());
        assertEquals(0L, ring.remainingCapacity());

        // Consumer advances past slots 0 and 1 -> 2 slots freed
        consumer.setRelease(1L);
        assertEquals(2L, ring.remainingCapacity());

        long nextSeq = ring.tryNext().orElseThrow();
        assertEquals(4L, nextSeq);
        ring.set(nextSeq, 400);
        ring.publish(nextSeq);
        assertEquals(400, ring.get(4L));
    }

    @Test
    void multiProducerMultiConsumerTransfersAllEventsAcrossWrapAround() throws InterruptedException {
        int producers = 4;
        int eventsPerProducer = 200;
        int totalEvents = producers * eventsPerProducer;

        MultiProducerRingSequencer<Integer> ring = new MultiProducerRingSequencer<>(64, WaitStrategy.YIELDING);
        Sequence c1Seq = ring.newConsumerSequence();
        Sequence c2Seq = ring.newConsumerSequence();
        ConsumerSequenceBarrier b1 = ring.newBarrier();
        ConsumerSequenceBarrier b2 = ring.newBarrier();

        Set<Integer> c1Seen = ConcurrentHashMap.newKeySet();
        Set<Integer> c2Seen = ConcurrentHashMap.newKeySet();
        ExecutorService pool = Executors.newFixedThreadPool(producers + 2);
        CountDownLatch consumersDone = new CountDownLatch(2);

        Runnable consumer1 = () -> {
            long next = 0L;
            try {
                while (next < totalEvents) {
                    long available = b1.waitFor(next);
                    for (long seq = next; seq <= available; seq++) {
                        c1Seen.add(ring.get(seq));
                    }
                    c1Seq.setRelease(available);
                    next = available + 1;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                consumersDone.countDown();
            }
        };

        Runnable consumer2 = () -> {
            long next = 0L;
            try {
                while (next < totalEvents) {
                    long available = b2.waitFor(next);
                    for (long seq = next; seq <= available; seq++) {
                        c2Seen.add(ring.get(seq));
                    }
                    c2Seq.setRelease(available);
                    next = available + 1;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                consumersDone.countDown();
            }
        };

        pool.submit(consumer1);
        pool.submit(consumer2);

        for (int p = 0; p < producers; p++) {
            int base = p * eventsPerProducer;
            pool.submit(() -> {
                for (int i = 0; i < eventsPerProducer; i++) {
                    ring.publishEvent(base + i);
                }
            });
        }

        assertTrue(consumersDone.await(5, TimeUnit.SECONDS));
        pool.shutdownNow();

        assertEquals(totalEvents, c1Seen.size());
        assertEquals(totalEvents, c2Seen.size());
    }

    @Test
    void stagedConsumerBarrierEnforcesUpstreamDependencyOrdering() throws InterruptedException {
        MultiProducerRingSequencer<String> ring = new MultiProducerRingSequencer<>(16);
        Sequence stage1 = ring.newConsumerSequence();
        Sequence stage2 = ring.newConsumerSequence();
        ConsumerSequenceBarrier stage2Barrier = ring.newBarrier(stage1);

        ring.publishEvent("msg-0");
        ring.publishEvent("msg-1");

        // Stage 2 cannot pass until stage 1 advances
        assertEquals(-1L, stage2Barrier.waitFor(0L, Duration.ofMillis(20)));

        // Advance stage 1 to 0 -> stage 2 can now read 0 (and only 0)
        stage1.setRelease(0L);
        assertEquals(0L, stage2Barrier.waitFor(0L, Duration.ofMillis(200)));
        stage2.setRelease(0L);

        // Advance stage 1 to 1 -> stage 2 can read 1
        stage1.setRelease(1L);
        assertEquals(1L, stage2Barrier.waitFor(1L, Duration.ofMillis(200)));
        stage2.setRelease(1L);
    }

    @Test
    void validatesPowerOfTwoBufferSizeAndBarrierAlertUnblocksWaiter() throws InterruptedException {
        assertThrows(IllegalArgumentException.class, () -> new MultiProducerRingSequencer<>(1));
        assertThrows(IllegalArgumentException.class, () -> new MultiProducerRingSequencer<>(6));
        assertThrows(IllegalArgumentException.class, () -> new MultiProducerRingSequencer<>(0));

        MultiProducerRingSequencer<String> ring = new MultiProducerRingSequencer<>(8);
        ConsumerSequenceBarrier barrier = ring.newBarrier();
        CountDownLatch returned = new CountDownLatch(1);
        AtomicInteger result = new AtomicInteger(99);

        Thread waiter = Thread.ofVirtual().start(() -> {
            try {
                result.set((int) barrier.waitFor(0L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                returned.countDown();
            }
        });

        Thread.sleep(25);
        barrier.alert();
        assertTrue(returned.await(2, TimeUnit.SECONDS));
        waiter.join(2_000);
        assertEquals(-1, result.get());
        assertTrue(barrier.isAlerted());
    }
}
