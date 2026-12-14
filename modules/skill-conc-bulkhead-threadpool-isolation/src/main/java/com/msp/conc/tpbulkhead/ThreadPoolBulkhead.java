package com.msp.conc.tpbulkhead;

import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;

/**
 * Isolated fixed-size thread-pool bulkhead with a bounded waiting queue to prevent
 * slow downstream calls from exhausting caller threads.
 */
public final class ThreadPoolBulkhead implements AutoCloseable {

    public static final class BulkheadRejectedException extends RuntimeException {
        public BulkheadRejectedException(String message) {
            super(message);
        }
    }

    private final ThreadPoolExecutor executor;
    private final LongAdder submitted = new LongAdder();
    private final LongAdder rejected = new LongAdder();

    public ThreadPoolBulkhead(String name, int maxThreads, int queueCapacity) {
        Objects.requireNonNull(name, "name");
        if (maxThreads <= 0 || queueCapacity <= 0) {
            throw new IllegalArgumentException("maxThreads and queueCapacity must be positive");
        }
        AtomicInteger seq = new AtomicInteger(1);
        this.executor = new ThreadPoolExecutor(
                maxThreads,
                maxThreads,
                30L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queueCapacity),
                r -> {
                    Thread t = new Thread(r, "bulkhead-" + name + "-" + seq.getAndIncrement());
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

    public <T> CompletableFuture<T> submit(Supplier<T> task) {
        Objects.requireNonNull(task, "task");
        try {
            CompletableFuture<T> cf = CompletableFuture.supplyAsync(task, executor);
            submitted.increment();
            return cf;
        } catch (RejectedExecutionException e) {
            rejected.increment();
            throw new BulkheadRejectedException("ThreadPool bulkhead queue full");
        }
    }

    public int queuedTasks() { return executor.getQueue().size(); }
    public long submittedCount() { return submitted.sum(); }
    public long rejectedCount() { return rejected.sum(); }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
