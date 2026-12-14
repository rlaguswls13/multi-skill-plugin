package com.msp.test.stress;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

/**
 * Barrier-synchronized multi-threaded concurrency stress runner collecting failures and throughput metrics (Pure Java 21).
 */
public final class ConcurrencyStressRunner {

    public record StressReport(int threads, int iterationsPerThread, int totalCompleted,
                               List<Throwable> failures, long elapsedNanos) {
        public boolean succeeded() {
            return failures.isEmpty() && totalCompleted == threads * iterationsPerThread;
        }
    }

    private ConcurrencyStressRunner() {
    }

    public static StressReport run(int threads, int iterationsPerThread, long timeoutMillis, IntConsumer task) {
        if (threads < 1 || iterationsPerThread < 1 || timeoutMillis < 1) {
            throw new IllegalArgumentException("threads, iterationsPerThread, and timeoutMillis must be >= 1");
        }
        Objects.requireNonNull(task, "task");

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        List<Throwable> failures = new CopyOnWriteArrayList<>();
        AtomicInteger completed = new AtomicInteger();

        for (int t = 0; t < threads; t++) {
            final int threadIndex = t;
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    for (int i = 0; i < iterationsPerThread; i++) {
                        task.accept(threadIndex * iterationsPerThread + i);
                        completed.incrementAndGet();
                    }
                } catch (Throwable ex) {
                    failures.add(ex);
                } finally {
                    done.countDown();
                }
            });
        }

        long t0 = System.nanoTime();
        try {
            ready.await(timeoutMillis, TimeUnit.MILLISECONDS);
            t0 = System.nanoTime();
            start.countDown();
            if (!done.await(timeoutMillis, TimeUnit.MILLISECONDS)) {
                failures.add(new IllegalStateException("Stress run timed out after " + timeoutMillis + "ms"));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            failures.add(e);
        } finally {
            pool.shutdownNow();
        }
        return new StressReport(threads, iterationsPerThread, completed.get(), List.copyOf(failures),
                System.nanoTime() - t0);
    }
}
