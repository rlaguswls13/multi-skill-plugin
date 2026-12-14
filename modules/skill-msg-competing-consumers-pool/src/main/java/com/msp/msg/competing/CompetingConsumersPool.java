package com.msp.msg.competing;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * EIP Competing Consumers worker pool with bounded queue, automatic retries, and dead-letter capture (Pure Java 21).
 */
public final class CompetingConsumersPool<T> implements AutoCloseable {

    public record DeadLetter<T>(T payload, int attempts, String lastError) {
    }

    public record PoolStats(long submitted, long succeeded, long retried, long deadLettered, int pending) {
    }

    private record Envelope<T>(T payload, int attempt) {
    }

    private final BlockingQueue<Envelope<T>> queue;
    private final Consumer<T> handler;
    private final int maxAttempts;
    private final ExecutorService workers;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicLong submitted = new AtomicLong();
    private final AtomicLong succeeded = new AtomicLong();
    private final AtomicLong retried = new AtomicLong();
    private final List<DeadLetter<T>> deadLetters = new CopyOnWriteArrayList<>();

    public CompetingConsumersPool(int workerCount, int queueCapacity, int maxAttempts, Consumer<T> handler) {
        if (workerCount < 1) throw new IllegalArgumentException("workerCount must be >= 1");
        if (queueCapacity < 1) throw new IllegalArgumentException("queueCapacity must be >= 1");
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be >= 1");
        this.handler = Objects.requireNonNull(handler, "handler");
        this.maxAttempts = maxAttempts;
        this.queue = new LinkedBlockingQueue<>(queueCapacity);
        this.workers = Executors.newFixedThreadPool(workerCount);
        this.running.set(true);
        for (int i = 0; i < workerCount; i++) {
            workers.submit(this::workerLoop);
        }
    }

    public boolean submit(T message) {
        Objects.requireNonNull(message, "message");
        if (!running.get()) return false;
        boolean ok = queue.offer(new Envelope<>(message, 1));
        if (ok) submitted.incrementAndGet();
        return ok;
    }

    public List<DeadLetter<T>> deadLetters() {
        return List.copyOf(deadLetters);
    }

    public PoolStats stats() {
        return new PoolStats(submitted.get(), succeeded.get(), retried.get(), deadLetters.size(), queue.size());
    }

    public boolean awaitIdle(long timeoutMs) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs);
        while (System.nanoTime() < deadline) {
            if (queue.isEmpty() && (succeeded.get() + deadLetters.size()) >= submitted.get()) {
                return true;
            }
            Thread.sleep(5);
        }
        return queue.isEmpty() && (succeeded.get() + deadLetters.size()) >= submitted.get();
    }

    private void workerLoop() {
        while (running.get() || !queue.isEmpty()) {
            try {
                Envelope<T> env = queue.poll(20, TimeUnit.MILLISECONDS);
                if (env == null) continue;
                try {
                    handler.accept(env.payload());
                    succeeded.incrementAndGet();
                } catch (RuntimeException ex) {
                    if (env.attempt() < maxAttempts) {
                        retried.incrementAndGet();
                        if (!queue.offer(new Envelope<>(env.payload(), env.attempt() + 1))) {
                            deadLetters.add(new DeadLetter<>(env.payload(), env.attempt(), ex.getMessage()));
                        }
                    } else {
                        deadLetters.add(new DeadLetter<>(env.payload(), env.attempt(),
                                ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()));
                    }
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    @Override
    public void close() {
        running.set(false);
        workers.shutdown();
        try {
            if (!workers.awaitTermination(2, TimeUnit.SECONDS)) {
                workers.shutdownNow();
            }
        } catch (InterruptedException e) {
            workers.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
