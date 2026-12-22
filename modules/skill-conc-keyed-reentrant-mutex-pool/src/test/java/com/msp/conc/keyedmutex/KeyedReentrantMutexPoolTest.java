package com.msp.conc.keyedmutex;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class KeyedReentrantMutexPoolTest {

    @Test
    void serializesSameKeyAndCleansUpAfterRelease() throws Exception {
        var pool = new KeyedReentrantMutexPool<String>();
        int[] counter = {0};
        ExecutorService exec = Executors.newFixedThreadPool(4);
        CountDownLatch latch = new CountDownLatch(1);
        for (int i = 0; i < 4; i++) {
            exec.submit(() -> {
                try {
                    latch.await();
                    for (int j = 0; j < 50; j++) {
                        pool.withLock("user-42", () -> ++counter[0]);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }
        latch.countDown();
        exec.shutdown();
        assertTrue(exec.awaitTermination(5, TimeUnit.SECONDS));
        assertEquals(200, counter[0]);
        assertEquals(0, pool.activeKeyCount());
    }

    @Test
    void supportsReentrancyOnSameThread() {
        var pool = new KeyedReentrantMutexPool<String>();
        String res = pool.withLock("order-1", () -> pool.withLock("order-1", () -> "ok"));
        assertEquals("ok", res);
        assertEquals(0, pool.activeKeyCount());
    }

    @Test
    void rejectsNullKey() {
        var pool = new KeyedReentrantMutexPool<String>();
        assertThrows(NullPointerException.class, () -> pool.acquire(null));
    }
}
