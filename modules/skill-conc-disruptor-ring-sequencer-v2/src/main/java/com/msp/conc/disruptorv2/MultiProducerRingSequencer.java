package com.msp.conc.disruptorv2;

import java.util.Objects;
import java.util.OptionalLong;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Lock-free multi-producer / multi-consumer power-of-two ring buffer sequencer (Disruptor v2 style).
 *
 * <p>Uses CAS claiming on the producer cursor, wrap-around generation tracking via an
 * {@link AtomicIntegerArray} availability buffer (so out-of-order multi-producer publications never
 * expose torn gaps to consumers), and consumer gating sequences to prevent overwriting unconsumed slots.
 */
public final class MultiProducerRingSequencer<T> {

    private final int bufferSize;
    private final int indexMask;
    private final int indexShift;
    private final WaitStrategy waitStrategy;

    private final Object[] entries;
    private final AtomicLong cursor = new AtomicLong(Sequence.INITIAL_VALUE);
    private final AtomicLong cachedGatingSequence = new AtomicLong(Sequence.INITIAL_VALUE);
    private final AtomicIntegerArray availableBuffer;
    private final CopyOnWriteArrayList<Sequence> gatingSequences = new CopyOnWriteArrayList<>();

    public MultiProducerRingSequencer(int bufferSize) {
        this(bufferSize, WaitStrategy.YIELDING);
    }

    public MultiProducerRingSequencer(int bufferSize, WaitStrategy waitStrategy) {
        if (bufferSize < 2 || (bufferSize & (bufferSize - 1)) != 0) {
            throw new IllegalArgumentException("bufferSize must be a power of two >= 2, got: " + bufferSize);
        }
        this.bufferSize = bufferSize;
        this.indexMask = bufferSize - 1;
        this.indexShift = Integer.numberOfTrailingZeros(bufferSize);
        this.waitStrategy = Objects.requireNonNull(waitStrategy, "waitStrategy must not be null");
        this.entries = new Object[bufferSize];
        this.availableBuffer = new AtomicIntegerArray(bufferSize);
        for (int i = 0; i < bufferSize; i++) {
            this.availableBuffer.set(i, -1);
        }
    }

    public int bufferSize() {
        return bufferSize;
    }

    public long cursor() {
        return cursor.get();
    }

    /**
     * Registers and returns a new gating consumer {@link Sequence} initialized to {@code -1}.
     */
    public Sequence newConsumerSequence() {
        Sequence seq = new Sequence(Sequence.INITIAL_VALUE);
        gatingSequences.add(seq);
        return seq;
    }

    public void addGatingSequence(Sequence sequence) {
        Objects.requireNonNull(sequence, "sequence must not be null");
        gatingSequences.add(sequence);
    }

    public boolean removeGatingSequence(Sequence sequence) {
        return gatingSequences.remove(sequence);
    }

    /**
     * Creates a {@link ConsumerSequenceBarrier} optionally dependent on upstream consumer sequences.
     */
    public ConsumerSequenceBarrier newBarrier(Sequence... dependencies) {
        Objects.requireNonNull(dependencies, "dependencies must not be null");
        return new ConsumerSequenceBarrier(this, dependencies, waitStrategy);
    }

    /**
     * Claims the next single sequence via lock-free CAS, waiting if the ring buffer is full.
     */
    public long next() {
        return next(1);
    }

    /**
     * Claims {@code n} contiguous sequences via lock-free CAS, returning the highest claimed sequence.
     */
    public long next(int n) {
        if (n < 1 || n > bufferSize) {
            throw new IllegalArgumentException("n must be in [1, bufferSize], got: " + n);
        }
        long current;
        long next;
        while (true) {
            current = cursor.get();
            next = current + n;
            long wrapPoint = next - bufferSize;
            long cachedGating = cachedGatingSequence.get();

            if (wrapPoint > cachedGating || cachedGating > current) {
                long gatingSequence = minimumGatingSequence(current);
                if (wrapPoint > gatingSequence) {
                    waitStrategy.pause();
                    continue;
                }
                cachedGatingSequence.set(gatingSequence);
            } else if (cursor.compareAndSet(current, next)) {
                return next;
            }
        }
    }

    /**
     * Non-blocking single-slot CAS claim.
     */
    public OptionalLong tryNext() {
        return tryNext(1);
    }

    /**
     * Non-blocking {@code n}-slot CAS claim; returns empty if insufficient free capacity.
     */
    public OptionalLong tryNext(int n) {
        if (n < 1 || n > bufferSize) {
            throw new IllegalArgumentException("n must be in [1, bufferSize], got: " + n);
        }
        while (true) {
            long current = cursor.get();
            long next = current + n;
            if (!hasAvailableCapacity(n, current)) {
                return OptionalLong.empty();
            }
            if (cursor.compareAndSet(current, next)) {
                return OptionalLong.of(next);
            }
        }
    }

    /**
     * Stores an event at the ring slot corresponding to {@code sequence}.
     */
    public void set(long sequence, T event) {
        entries[calculateIndex(sequence)] = event;
    }

    /**
     * Marks {@code sequence} as published and visible to consumers.
     */
    public void publish(long sequence) {
        setAvailable(sequence);
    }

    /**
     * Marks the inclusive range {@code [lo, hi]} as published and visible to consumers.
     */
    public void publish(long lo, long hi) {
        for (long seq = lo; seq <= hi; seq++) {
            setAvailable(seq);
        }
    }

    /**
     * Convenience method: claims one slot, writes {@code event}, and publishes it.
     */
    public long publishEvent(T event) {
        long seq = next();
        set(seq, event);
        publish(seq);
        return seq;
    }

    /**
     * Reads the event stored at {@code sequence}.
     */
    @SuppressWarnings("unchecked")
    public T get(long sequence) {
        return (T) entries[calculateIndex(sequence)];
    }

    /**
     * Returns whether {@code sequence} has been published for its current wrap generation.
     */
    public boolean isAvailable(long sequence) {
        int index = calculateIndex(sequence);
        int flag = calculateAvailabilityFlag(sequence);
        return availableBuffer.getAcquire(index) == flag;
    }

    /**
     * Scans from {@code lowerBound} up to {@code availableSequence} and returns the highest
     * contiguously published sequence (stopping before the first unpublished gap).
     */
    public long getHighestPublishedSequence(long lowerBound, long availableSequence) {
        for (long seq = lowerBound; seq <= availableSequence; seq++) {
            if (!isAvailable(seq)) {
                return seq - 1L;
            }
        }
        return availableSequence;
    }

    public long remainingCapacity() {
        long consumed = minimumGatingSequence(cursor.get());
        long produced = cursor.get();
        return bufferSize - (produced - consumed);
    }

    private boolean hasAvailableCapacity(int requiredCapacity, long currentCursor) {
        long wrapPoint = (currentCursor + requiredCapacity) - bufferSize;
        long cachedGating = cachedGatingSequence.get();
        if (wrapPoint > cachedGating || cachedGating > currentCursor) {
            long minSequence = minimumGatingSequence(currentCursor);
            cachedGatingSequence.set(minSequence);
            return wrapPoint <= minSequence;
        }
        return true;
    }

    private long minimumGatingSequence(long defaultMinimum) {
        long minimum = defaultMinimum;
        for (Sequence seq : gatingSequences) {
            long value = seq.getAcquire();
            if (value < minimum) {
                minimum = value;
            }
        }
        return minimum;
    }

    private void setAvailable(long sequence) {
        int index = calculateIndex(sequence);
        int flag = calculateAvailabilityFlag(sequence);
        availableBuffer.setRelease(index, flag);
    }

    private int calculateIndex(long sequence) {
        return ((int) sequence) & indexMask;
    }

    private int calculateAvailabilityFlag(long sequence) {
        return (int) (sequence >>> indexShift);
    }
}
