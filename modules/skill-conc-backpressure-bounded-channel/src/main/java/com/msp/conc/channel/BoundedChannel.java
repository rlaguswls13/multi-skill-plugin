package com.msp.conc.channel;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Go-channel style bounded backpressure message channel.
 *
 * <p>Supports multi-producer / multi-consumer blocking, timed, and non-blocking send/receive
 * operations, configurable {@link OverflowPolicy}, and Go-style {@link #close()} semantics where
 * receivers drain all remaining buffered items before observing EOF ({@link Optional#empty()}).
 */
public final class BoundedChannel<T> implements AutoCloseable {

    private final Object[] buffer;
    private final OverflowPolicy overflowPolicy;
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition notEmpty = lock.newCondition();
    private final Condition notFull = lock.newCondition();

    private int head;
    private int tail;
    private int count;
    private boolean closed;

    private long totalSent;
    private long totalReceived;
    private long totalDropped;

    public BoundedChannel(int capacity) {
        this(capacity, OverflowPolicy.BLOCK);
    }

    public BoundedChannel(int capacity, OverflowPolicy overflowPolicy) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be > 0");
        }
        this.buffer = new Object[capacity];
        this.overflowPolicy = Objects.requireNonNull(overflowPolicy, "overflowPolicy must not be null");
    }

    /**
     * Sends an item into the channel.
     *
     * @return {@code true} if the item was buffered, {@code false} if dropped by {@link OverflowPolicy#DROP_NEWEST}
     * @throws ChannelClosedException if the channel is closed before or while waiting
     */
    public boolean send(T item) throws InterruptedException {
        Objects.requireNonNull(item, "item must not be null");
        lock.lockInterruptibly();
        try {
            if (closed) {
                throw new ChannelClosedException("Cannot send to closed channel");
            }
            if (count == buffer.length) {
                if (overflowPolicy == OverflowPolicy.DROP_NEWEST) {
                    totalDropped++;
                    return false;
                }
                if (overflowPolicy == OverflowPolicy.DROP_OLDEST) {
                    evictHead();
                    enqueue(item);
                    return true;
                }
                while (count == buffer.length && !closed) {
                    notFull.await();
                }
                if (closed) {
                    throw new ChannelClosedException("Channel closed while waiting to send");
                }
            }
            enqueue(item);
            return true;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Non-blocking send attempt.
     */
    public ChannelSendResult trySend(T item) {
        Objects.requireNonNull(item, "item must not be null");
        lock.lock();
        try {
            if (closed) {
                return ChannelSendResult.CLOSED;
            }
            if (count == buffer.length) {
                return switch (overflowPolicy) {
                    case BLOCK -> ChannelSendResult.FULL;
                    case DROP_NEWEST -> {
                        totalDropped++;
                        yield ChannelSendResult.DROPPED;
                    }
                    case DROP_OLDEST -> {
                        evictHead();
                        enqueue(item);
                        yield ChannelSendResult.SENT;
                    }
                };
            }
            enqueue(item);
            return ChannelSendResult.SENT;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Timed send attempt waiting up to {@code timeout} when {@link OverflowPolicy#BLOCK} is active.
     */
    public ChannelSendResult sendTimeout(T item, Duration timeout) throws InterruptedException {
        Objects.requireNonNull(item, "item must not be null");
        Objects.requireNonNull(timeout, "timeout must not be null");
        if (timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must not be negative");
        }

        long nanos = timeout.toNanos();
        lock.lockInterruptibly();
        try {
            if (closed) {
                return ChannelSendResult.CLOSED;
            }
            if (count == buffer.length) {
                if (overflowPolicy == OverflowPolicy.DROP_NEWEST) {
                    totalDropped++;
                    return ChannelSendResult.DROPPED;
                }
                if (overflowPolicy == OverflowPolicy.DROP_OLDEST) {
                    evictHead();
                    enqueue(item);
                    return ChannelSendResult.SENT;
                }
                while (count == buffer.length && !closed) {
                    if (nanos <= 0L) {
                        return ChannelSendResult.TIMED_OUT;
                    }
                    nanos = notFull.awaitNanos(nanos);
                }
                if (closed) {
                    return ChannelSendResult.CLOSED;
                }
            }
            enqueue(item);
            return ChannelSendResult.SENT;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Blocks until an item is available or the channel is closed and fully drained.
     *
     * @return {@link Optional#of(Object)} with the next item, or {@link Optional#empty()} when closed &amp; empty
     */
    public Optional<T> receive() throws InterruptedException {
        lock.lockInterruptibly();
        try {
            while (count == 0 && !closed) {
                notEmpty.await();
            }
            if (count == 0) {
                return Optional.empty();
            }
            return Optional.of(dequeue());
        } finally {
            lock.unlock();
        }
    }

    /**
     * Non-blocking receive attempt.
     */
    public ChannelReceiveResult<T> tryReceive() {
        lock.lock();
        try {
            if (count > 0) {
                return ChannelReceiveResult.of(dequeue());
            }
            return closed ? ChannelReceiveResult.closedEmpty() : ChannelReceiveResult.empty();
        } finally {
            lock.unlock();
        }
    }

    /**
     * Timed receive attempt waiting up to {@code timeout} for an item or channel close.
     */
    public ChannelReceiveResult<T> receiveTimeout(Duration timeout) throws InterruptedException {
        Objects.requireNonNull(timeout, "timeout must not be null");
        if (timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must not be negative");
        }
        long nanos = timeout.toNanos();
        lock.lockInterruptibly();
        try {
            while (count == 0 && !closed) {
                if (nanos <= 0L) {
                    return ChannelReceiveResult.empty();
                }
                nanos = notEmpty.awaitNanos(nanos);
            }
            if (count > 0) {
                return ChannelReceiveResult.of(dequeue());
            }
            return ChannelReceiveResult.closedEmpty();
        } finally {
            lock.unlock();
        }
    }

    /**
     * Immediately drains all currently buffered items in FIFO order without blocking.
     */
    public List<T> drainRemaining() {
        lock.lock();
        try {
            List<T> drained = new ArrayList<>(count);
            while (count > 0) {
                drained.add(dequeue());
            }
            return drained;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Closes the channel (idempotent). Producers can no longer send; receivers will drain
     * remaining buffered items and then receive EOF.
     */
    @Override
    public void close() {
        lock.lock();
        try {
            if (!closed) {
                closed = true;
                notEmpty.signalAll();
                notFull.signalAll();
            }
        } finally {
            lock.unlock();
        }
    }

    public boolean isClosed() {
        lock.lock();
        try {
            return closed;
        } finally {
            lock.unlock();
        }
    }

    public int size() {
        lock.lock();
        try {
            return count;
        } finally {
            lock.unlock();
        }
    }

    public int capacity() {
        return buffer.length;
    }

    public ChannelStats stats() {
        lock.lock();
        try {
            return new ChannelStats(
                    buffer.length,
                    count,
                    closed,
                    overflowPolicy,
                    totalSent,
                    totalReceived,
                    totalDropped
            );
        } finally {
            lock.unlock();
        }
    }

    private void enqueue(T item) {
        buffer[tail] = item;
        tail = (tail + 1) % buffer.length;
        count++;
        totalSent++;
        notEmpty.signal();
    }

    @SuppressWarnings("unchecked")
    private T dequeue() {
        T item = (T) buffer[head];
        buffer[head] = null;
        head = (head + 1) % buffer.length;
        count--;
        totalReceived++;
        notFull.signal();
        return item;
    }

    private void evictHead() {
        buffer[head] = null;
        head = (head + 1) % buffer.length;
        count--;
        totalDropped++;
    }
}
