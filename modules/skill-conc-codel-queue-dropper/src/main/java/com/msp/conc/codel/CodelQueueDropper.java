package com.msp.conc.codel;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * Thread-safe CoDel (Controlled Delay, RFC 8289) Active Queue Management (AQM) overload dropper.
 *
 * <p>Tracks each item's queue sojourn time ({@code dequeueTime - enqueueTime}). If sojourn time
 * remains at or above {@code targetDelay} continuously for at least {@code interval}, the dropper
 * enters the dropping state and drops head items at an inverse-square-root cadence
 * ({@code interval / sqrt(dropCount)}) until sojourn time falls below {@code targetDelay}.
 *
 * @param <T> queued payload type
 */
public final class CodelQueueDropper<T> {

    private record QueuedItem<T>(T payload, long enqueueNanos) {
    }

    private final CodelConfig config;
    private final LongSupplier nanoClock;
    private final Deque<QueuedItem<T>> queue = new ArrayDeque<>();

    private boolean dropping;
    private boolean aboveTarget;
    private long firstAboveTimeNanos;
    private long dropNextNanos;
    private int dropCount;

    private long lastSojournNanos;
    private long totalEnqueued;
    private long totalDelivered;
    private long totalSojournDropped;
    private long totalCapacityDropped;

    public CodelQueueDropper(CodelConfig config) {
        this(config, System::nanoTime);
    }

    public CodelQueueDropper(CodelConfig config, LongSupplier nanoClock) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock must not be null");
    }

    /**
     * Enqueues an item stamped with the current clock time.
     *
     * @param item non-null item to enqueue
     * @return {@code true} if accepted, {@code false} if rejected due to {@code maxQueueCapacity}
     */
    public synchronized boolean enqueue(T item) {
        Objects.requireNonNull(item, "item must not be null");
        if (queue.size() >= config.maxQueueCapacity()) {
            totalCapacityDropped++;
            return false;
        }
        queue.addLast(new QueuedItem<>(item, nanoClock.getAsLong()));
        totalEnqueued++;
        return true;
    }

    /**
     * Dequeues the next deliverable item, dropping stale items according to the CoDel control law.
     *
     * @return the next item to process, or {@link Optional#empty()} if the queue is empty or all
     *         queued items were dropped due to sustained sojourn delay
     */
    public synchronized Optional<T> dequeue() {
        long now = nanoClock.getAsLong();
        QueuedItem<T> item = queue.pollFirst();
        if (item == null) {
            aboveTarget = false;
            dropping = false;
            return Optional.empty();
        }

        boolean okToDrop = evaluateSojourn(item, now);

        if (dropping) {
            if (!okToDrop) {
                dropping = false;
            } else {
                while (now >= dropNextNanos && dropping) {
                    totalSojournDropped++;
                    dropCount++;
                    item = queue.pollFirst();
                    if (item == null) {
                        dropping = false;
                        aboveTarget = false;
                        return Optional.empty();
                    }
                    okToDrop = evaluateSojourn(item, now);
                    if (!okToDrop) {
                        dropping = false;
                    } else {
                        dropNextNanos = controlLaw(dropNextNanos, dropCount);
                    }
                }
            }
        } else if (okToDrop) {
            // Sustained sojourn delay >= target for >= interval -> enter dropping state
            totalSojournDropped++;
            dropping = true;
            dropCount = 1;
            dropNextNanos = controlLaw(now, dropCount);

            item = queue.pollFirst();
            if (item == null) {
                dropping = false;
                aboveTarget = false;
                return Optional.empty();
            }
            evaluateSojourn(item, now);
        }

        totalDelivered++;
        return Optional.of(item.payload());
    }

    public synchronized int size() {
        return queue.size();
    }

    public synchronized boolean isEmpty() {
        return queue.isEmpty();
    }

    public synchronized boolean isDropping() {
        return dropping;
    }

    public CodelConfig config() {
        return config;
    }

    public synchronized CodelSnapshot snapshot() {
        return new CodelSnapshot(
                queue.size(),
                dropping,
                dropCount,
                lastSojournNanos,
                totalEnqueued,
                totalDelivered,
                totalSojournDropped,
                totalCapacityDropped
        );
    }

    private boolean evaluateSojourn(QueuedItem<T> item, long nowNanos) {
        long sojourn = Math.max(0L, nowNanos - item.enqueueNanos());
        lastSojournNanos = sojourn;

        if (sojourn < config.targetDelayNanos()) {
            aboveTarget = false;
            return false;
        }
        if (!aboveTarget) {
            aboveTarget = true;
            firstAboveTimeNanos = nowNanos + config.intervalNanos();
            return false;
        }
        return nowNanos >= firstAboveTimeNanos;
    }

    private long controlLaw(long baseTimeNanos, int count) {
        long step = (long) (config.intervalNanos() / Math.sqrt(Math.max(1, count)));
        return baseTimeNanos + Math.max(1L, step);
    }
}
