package com.msp.conc.treiber;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class LockFreeTreiberStackTest {

    @Test
    void pushesPeeksAndPopsInLifoOrder() {
        var stack = new LockFreeTreiberStack<String>();
        assertTrue(stack.isEmpty());
        stack.push("a");
        stack.push("b");
        assertEquals(2, stack.size());
        assertEquals(Optional.of("b"), stack.peek());
        assertEquals(Optional.of("b"), stack.pop());
        assertEquals(Optional.of("a"), stack.pop());
        assertEquals(Optional.empty(), stack.pop());
    }

    @Test
    void handlesConcurrentMultiThreadedPushAndPopWithoutLoss() throws Exception {
        var stack = new LockFreeTreiberStack<Integer>();
        int threads = 4;
        int perThread = 500;
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                final int base = t * perThread;
                futures.add(pool.submit(() -> {
                    try { start.await(); } catch (InterruptedException ignored) {}
                    for (int i = 0; i < perThread; i++) {
                        stack.push(base + i);
                    }
                }));
            }
            start.countDown();
            for (Future<?> f : futures) f.get();
        }
        assertEquals(threads * perThread, stack.size());
        AtomicInteger popped = new AtomicInteger();
        while (stack.pop().isPresent()) popped.incrementAndGet();
        assertEquals(threads * perThread, popped.get());
    }

    @Test
    void rejectsNullPush() {
        var stack = new LockFreeTreiberStack<String>();
        assertThrows(NullPointerException.class, () -> stack.push(null));
    }
}
