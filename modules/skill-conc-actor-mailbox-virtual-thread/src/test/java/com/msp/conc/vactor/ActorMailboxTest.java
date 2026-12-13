package com.msp.conc.vactor;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ActorMailboxTest {

    @Test
    void processesMessagesStrictlySequentiallyOnVirtualThread() throws Exception {
        // Non-thread-safe List mutated inside actor behavior without any external synchronization
        List<Integer> observed = new ArrayList<>();
        AtomicInteger concurrentInHandler = new AtomicInteger();
        AtomicInteger maxOverlap = new AtomicInteger();

        try (ActorMailbox<Integer> actor = ActorMailbox.ofConsumer("seq-actor", 256, msg -> {
            int in = concurrentInHandler.incrementAndGet();
            maxOverlap.accumulateAndGet(in, Math::max);
            assertTrue(Thread.currentThread().isVirtual());
            observed.add(msg);
            concurrentInHandler.decrementAndGet();
        })) {
            for (int i = 0; i < 100; i++) {
                assertTrue(actor.tell(i));
            }
            assertTrue(actor.shutdownGracefully(Duration.ofSeconds(3)));
            assertEquals(100, observed.size());
            assertEquals(1, maxOverlap.get());
            for (int i = 0; i < 100; i++) {
                assertEquals(i, observed.get(i));
            }
        }
    }

    @Test
    void askPatternReturnsTypedRepliesAndPropagatesErrors() throws Exception {
        try (ActorMailbox<String> actor = new ActorMailbox<>(
                ActorConfig.of("calc-actor", 32),
                msg -> {
                    if ("boom".equals(msg)) {
                        throw new IllegalArgumentException("bad command");
                    }
                    return msg.toUpperCase();
                }
        )) {
            String reply = actor.<String>ask("hello", Duration.ofSeconds(2)).get(2, TimeUnit.SECONDS);
            assertEquals("HELLO", reply);

            CompletableFuture<String> failed = actor.ask("boom", Duration.ofSeconds(2));
            ExecutionException ex = assertThrows(ExecutionException.class, () -> failed.get(2, TimeUnit.SECONDS));
            assertInstanceOf(IllegalArgumentException.class, ex.getCause());

            // Default RESUME strategy keeps actor alive after error
            String afterError = actor.<String>ask("still-alive", Duration.ofSeconds(2)).get(2, TimeUnit.SECONDS);
            assertEquals("STILL-ALIVE", afterError);
            assertEquals(2L, actor.stats().processedCount());
            assertEquals(1L, actor.stats().failedCount());
        }
    }

    @Test
    void boundedMailboxRejectsWhenFull() throws Exception {
        CountDownLatch blockHandler = new CountDownLatch(1);
        CountDownLatch startedFirst = new CountDownLatch(1);

        try (ActorMailbox<String> actor = new ActorMailbox<>(
                ActorConfig.of("bounded-actor", 2),
                msg -> {
                    startedFirst.countDown();
                    blockHandler.await(3, TimeUnit.SECONDS);
                    return "ok";
                }
        )) {
            assertTrue(actor.tell("m1"));
            assertTrue(startedFirst.await(2, TimeUnit.SECONDS));
            // m1 is being processed; fill the 2-slot mailbox
            assertTrue(actor.tell("m2"));
            assertTrue(actor.tell("m3"));
            // 4th message exceeds capacity -> rejected
            assertFalse(actor.tell("m4"));

            CompletableFuture<String> fullAsk = actor.ask("m5", Duration.ofSeconds(1));
            assertTrue(fullAsk.isCompletedExceptionally());
            assertEquals(2L, actor.stats().rejectedCount());

            blockHandler.countDown();
            assertTrue(actor.shutdownGracefully(Duration.ofSeconds(3)));
        }
    }

    @Test
    void stopSupervisionStrategyTerminatesActorOnError() throws Exception {
        ActorConfig cfg = new ActorConfig("strict-actor", 16, ActorSupervisionStrategy.stopOnError());
        try (ActorMailbox<String> actor = new ActorMailbox<>(cfg, msg -> {
            if ("fail".equals(msg)) {
                throw new RuntimeException("fatal");
            }
            return "ok:" + msg;
        })) {
            assertEquals("ok:1", actor.<String>ask("1", Duration.ofSeconds(2)).get(2, TimeUnit.SECONDS));

            CompletableFuture<String> failed = actor.ask("fail", Duration.ofSeconds(2));
            assertThrows(ExecutionException.class, () -> failed.get(2, TimeUnit.SECONDS));

            // Wait briefly for virtual thread to finish termination
            assertTrue(actor.shutdownGracefully(Duration.ofSeconds(2)));
            assertTrue(actor.isTerminated());
            assertFalse(actor.tell("after-stop"));
        }
    }

    @Test
    void virtualActorSystemSpawnsFindsAndShutsDownAllActorsCleanly() throws Exception {
        try (VirtualActorSystem system = new VirtualActorSystem()) {
            ActorMailbox<Integer> doubler = system.spawn("doubler", 32, n -> n * 2);
            ActorMailbox<Integer> tripler = system.spawn("tripler", 32, n -> n * 3);

            assertEquals(2, system.actorCount());
            assertTrue(system.find("doubler").isPresent());
            assertThrows(IllegalArgumentException.class, () -> system.spawn("doubler", 8, n -> n));

            int r1 = doubler.<Integer>ask(21, Duration.ofSeconds(2)).get(2, TimeUnit.SECONDS);
            int r2 = tripler.<Integer>ask(14, Duration.ofSeconds(2)).get(2, TimeUnit.SECONDS);
            assertEquals(42, r1);
            assertEquals(42, r2);

            assertTrue(system.shutdownAll(Duration.ofSeconds(3)));
            assertEquals(0, system.actorCount());
            assertTrue(doubler.isTerminated());
            assertTrue(tripler.isTerminated());
        }
    }
}
