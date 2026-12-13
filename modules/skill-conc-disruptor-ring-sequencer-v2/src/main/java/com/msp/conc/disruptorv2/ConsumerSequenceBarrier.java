package com.msp.conc.disruptorv2;

import java.time.Duration;
import java.util.Objects;

/**
 * Coordination barrier allowing consumers (and staged downstream consumers) to wait for
 * contiguously published sequences in a {@link MultiProducerRingSequencer}.
 */
public final class ConsumerSequenceBarrier {

    private final MultiProducerRingSequencer<?> sequencer;
    private final Sequence[] dependentSequences;
    private final WaitStrategy waitStrategy;
    private volatile boolean alerted;

    ConsumerSequenceBarrier(
            MultiProducerRingSequencer<?> sequencer,
            Sequence[] dependentSequences,
            WaitStrategy waitStrategy
    ) {
        this.sequencer = Objects.requireNonNull(sequencer, "sequencer must not be null");
        this.dependentSequences = dependentSequences.clone();
        this.waitStrategy = Objects.requireNonNull(waitStrategy, "waitStrategy must not be null");
    }

    /**
     * Waits until {@code sequence} is contiguously published (and all dependent upstream consumers
     * have reached at least {@code sequence}).
     *
     * @return the highest contiguous published sequence &gt;= {@code sequence}, or {@code -1L} if alerted
     */
    public long waitFor(long sequence) throws InterruptedException {
        if (sequence < 0L) {
            throw new IllegalArgumentException("sequence must be >= 0");
        }
        while (!alerted) {
            long available = availableSequence();
            if (available >= sequence) {
                long highest = sequencer.getHighestPublishedSequence(sequence, available);
                if (highest >= sequence) {
                    return highest;
                }
            }
            if (Thread.interrupted()) {
                throw new InterruptedException("Interrupted while waiting for sequence " + sequence);
            }
            waitStrategy.pause();
        }
        return Sequence.INITIAL_VALUE;
    }

    /**
     * Timed wait for {@code sequence}. Returns {@code -1L} if timed out or alerted.
     */
    public long waitFor(long sequence, Duration timeout) throws InterruptedException {
        if (sequence < 0L) {
            throw new IllegalArgumentException("sequence must be >= 0");
        }
        Objects.requireNonNull(timeout, "timeout must not be null");
        if (timeout.isNegative()) {
            throw new IllegalArgumentException("timeout must not be negative");
        }
        long deadline = System.nanoTime() + timeout.toNanos();
        while (!alerted) {
            long available = availableSequence();
            if (available >= sequence) {
                long highest = sequencer.getHighestPublishedSequence(sequence, available);
                if (highest >= sequence) {
                    return highest;
                }
            }
            if (System.nanoTime() >= deadline) {
                return Sequence.INITIAL_VALUE;
            }
            if (Thread.interrupted()) {
                throw new InterruptedException("Interrupted while waiting for sequence " + sequence);
            }
            waitStrategy.pause();
        }
        return Sequence.INITIAL_VALUE;
    }

    public void alert() {
        this.alerted = true;
    }

    public void clearAlert() {
        this.alerted = false;
    }

    public boolean isAlerted() {
        return alerted;
    }

    private long availableSequence() {
        long min = sequencer.cursor();
        for (Sequence dep : dependentSequences) {
            long depVal = dep.getAcquire();
            if (depVal < min) {
                min = depVal;
            }
        }
        return min;
    }
}
