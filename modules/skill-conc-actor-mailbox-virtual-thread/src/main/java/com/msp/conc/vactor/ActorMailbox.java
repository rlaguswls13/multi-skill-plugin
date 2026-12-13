package com.msp.conc.vactor;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

/**
 * Lightweight Java 21 Virtual Thread actor mailbox.
 *
 * <p>Each actor runs a dedicated Virtual Thread that drains its bounded FIFO mailbox strictly
 * sequentially, eliminating internal locking in actor state. Supports fire-and-forget ({@code tell}),
 * request-reply ({@code ask}), bounded capacity backpressure, pluggable supervision, and clean
 * graceful shutdown.
 */
public final class ActorMailbox<M> implements AutoCloseable {

    private final ActorConfig config;
    private final ActorBehavior<M> behavior;
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition notEmpty = lock.newCondition();
    private final Condition notFull = lock.newCondition();
    private final ArrayDeque<Envelope<M>> queue;
    private final Thread actorThread;

    private boolean accepting = true;
    private boolean forceStop = false;
    private volatile boolean terminated = false;

    private long processedCount;
    private long failedCount;
    private long rejectedCount;

    public ActorMailbox(ActorConfig config, ActorBehavior<M> behavior) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.behavior = Objects.requireNonNull(behavior, "behavior must not be null");
        this.queue = new ArrayDeque<>(Math.min(config.mailboxCapacity(), 64));
        this.actorThread = Thread.ofVirtual()
                .name("vactor-" + config.name())
                .start(this::runLoop);
    }

    public static <M> ActorMailbox<M> ofConsumer(String name, int mailboxCapacity, Consumer<M> consumer) {
        Objects.requireNonNull(consumer, "consumer must not be null");
        return new ActorMailbox<>(ActorConfig.of(name, mailboxCapacity), msg -> {
            consumer.accept(msg);
            return null;
        });
    }

    public String name() {
        return config.name();
    }

    public boolean isTerminated() {
        return terminated;
    }

    /**
     * Non-blocking fire-and-forget send. Returns {@code false} if mailbox is full or actor is stopped.
     */
    public boolean tell(M message) {
        Objects.requireNonNull(message, "message must not be null");
        lock.lock();
        try {
            if (!accepting || queue.size() >= config.mailboxCapacity()) {
                rejectedCount++;
                return false;
            }
            queue.addLast(new Envelope<>(message, null));
            notEmpty.signal();
            return true;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Blocking fire-and-forget send. Returns {@code false} if the actor stopped before space opened.
     */
    public boolean tellBlocking(M message) throws InterruptedException {
        Objects.requireNonNull(message, "message must not be null");
        lock.lockInterruptibly();
        try {
            while (accepting && queue.size() >= config.mailboxCapacity()) {
                notFull.await();
            }
            if (!accepting) {
                rejectedCount++;
                return false;
            }
            queue.addLast(new Envelope<>(message, null));
            notEmpty.signal();
            return true;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Request-reply pattern returning a {@link CompletableFuture} completed with the behavior's result.
     */
    @SuppressWarnings("unchecked")
    public <R> CompletableFuture<R> ask(M message, Duration timeout) {
        Objects.requireNonNull(message, "message must not be null");
        Objects.requireNonNull(timeout, "timeout must not be null");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout must be > 0");
        }

        CompletableFuture<Object> reply = new CompletableFuture<>();
        lock.lock();
        try {
            if (!accepting) {
                rejectedCount++;
                reply.completeExceptionally(new IllegalStateException("Actor '" + config.name() + "' is not accepting messages"));
                return (CompletableFuture<R>) reply;
            }
            if (queue.size() >= config.mailboxCapacity()) {
                rejectedCount++;
                reply.completeExceptionally(new IllegalStateException("Actor '" + config.name() + "' mailbox is full"));
                return (CompletableFuture<R>) reply;
            }
            queue.addLast(new Envelope<>(message, reply));
            notEmpty.signal();
        } finally {
            lock.unlock();
        }

        return (CompletableFuture<R>) reply.orTimeout(timeout.toNanos(), TimeUnit.NANOSECONDS);
    }

    /**
     * Stops accepting new messages, drains all queued messages sequentially, and waits up to {@code timeout}.
     */
    public boolean shutdownGracefully(Duration timeout) throws InterruptedException {
        Objects.requireNonNull(timeout, "timeout must not be null");
        lock.lock();
        try {
            accepting = false;
            notEmpty.signalAll();
            notFull.signalAll();
        } finally {
            lock.unlock();
        }
        actorThread.join(timeout);
        return !actorThread.isAlive();
    }

    /**
     * Immediately stops the actor, fails any remaining pending ask futures, and interrupts the actor thread.
     */
    public void shutdownNow() {
        lock.lock();
        try {
            accepting = false;
            forceStop = true;
            failAllQueued("Actor '" + config.name() + "' forced shutdown");
            notEmpty.signalAll();
            notFull.signalAll();
        } finally {
            lock.unlock();
        }
        actorThread.interrupt();
    }

    @Override
    public void close() {
        try {
            if (!shutdownGracefully(Duration.ofSeconds(5))) {
                shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            shutdownNow();
        }
    }

    public ActorStats stats() {
        lock.lock();
        try {
            return new ActorStats(
                    config.name(),
                    accepting,
                    terminated,
                    queue.size(),
                    processedCount,
                    failedCount,
                    rejectedCount
            );
        } finally {
            lock.unlock();
        }
    }

    private void runLoop() {
        try {
            while (true) {
                Envelope<M> envelope = takeNext();
                if (envelope == null) {
                    return;
                }
                processEnvelope(envelope);
            }
        } finally {
            lock.lock();
            try {
                accepting = false;
                failAllQueued("Actor '" + config.name() + "' terminated");
                notFull.signalAll();
            } finally {
                lock.unlock();
            }
            terminated = true;
        }
    }

    private Envelope<M> takeNext() {
        lock.lock();
        try {
            while (queue.isEmpty()) {
                if (!accepting || forceStop) {
                    return null;
                }
                try {
                    notEmpty.await();
                } catch (InterruptedException e) {
                    if (forceStop) {
                        return null;
                    }
                }
            }
            if (forceStop) {
                return null;
            }
            Envelope<M> next = queue.removeFirst();
            notFull.signal();
            return next;
        } finally {
            lock.unlock();
        }
    }

    private void processEnvelope(Envelope<M> envelope) {
        try {
            Object result = behavior.onMessage(envelope.message());
            lock.lock();
            try {
                processedCount++;
            } finally {
                lock.unlock();
            }
            if (envelope.replyFuture() != null) {
                envelope.replyFuture().complete(result);
            }
        } catch (Throwable error) {
            lock.lock();
            try {
                failedCount++;
            } finally {
                lock.unlock();
            }
            if (envelope.replyFuture() != null) {
                envelope.replyFuture().completeExceptionally(error);
            }
            SupervisionDirective directive = config.supervisionStrategy()
                    .onError(config.name(), envelope.message(), error);
            if (directive == SupervisionDirective.STOP) {
                lock.lock();
                try {
                    accepting = false;
                    forceStop = true;
                    failAllQueued("Actor '" + config.name() + "' stopped by supervision");
                    notEmpty.signalAll();
                    notFull.signalAll();
                } finally {
                    lock.unlock();
                }
            }
        }
    }

    private void failAllQueued(String reason) {
        while (!queue.isEmpty()) {
            Envelope<M> pending = queue.removeFirst();
            if (pending.replyFuture() != null && !pending.replyFuture().isDone()) {
                pending.replyFuture().completeExceptionally(new IllegalStateException(reason));
            }
        }
    }

    private record Envelope<M>(M message, CompletableFuture<Object> replyFuture) {
    }
}
