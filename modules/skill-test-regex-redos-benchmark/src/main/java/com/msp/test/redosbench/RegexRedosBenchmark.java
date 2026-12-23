package com.msp.test.redosbench;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/**
 * Pure Java 21 deterministic ReDoS catastrophic backtracking probe using step-bounded CharSequence.
 */
public final class RegexRedosBenchmark {

    public record ProbeResult(boolean vulnerable, long charReads, boolean stepBudgetExceeded) {
    }

    private static final class BudgetExceededException extends RuntimeException {
    }

    private static final class CountingCharSequence implements CharSequence {
        private final String delegate;
        private final long maxReads;
        private final AtomicLong reads = new AtomicLong();

        CountingCharSequence(String delegate, long maxReads) {
            this.delegate = delegate;
            this.maxReads = maxReads;
        }

        @Override public int length() { return delegate.length(); }

        @Override
        public char charAt(int index) {
            if (reads.incrementAndGet() > maxReads) {
                throw new BudgetExceededException();
            }
            return delegate.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return delegate.subSequence(start, end);
        }

        long reads() { return reads.get(); }
    }

    private RegexRedosBenchmark() {
    }

    /**
     * Tests regex against {@code repeatChar.repeat(repeatCount) + suffix} with a deterministic char-read budget.
     */
    public static ProbeResult probe(String regex, String repeatUnit, int repeatCount, String suffix, long maxCharReads) {
        Objects.requireNonNull(regex, "regex must not be null");
        Pattern pattern = Pattern.compile(regex);
        String payload = repeatUnit.repeat(repeatCount) + suffix;
        CountingCharSequence seq = new CountingCharSequence(payload, maxCharReads);
        try {
            pattern.matcher(seq).matches();
            return new ProbeResult(false, seq.reads(), false);
        } catch (BudgetExceededException e) {
            return new ProbeResult(true, seq.reads(), true);
        }
    }
}
