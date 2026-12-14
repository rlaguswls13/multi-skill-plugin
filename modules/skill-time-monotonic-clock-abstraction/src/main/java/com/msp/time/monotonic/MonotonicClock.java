package com.msp.time.monotonic;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Monotonic nanosecond clock abstraction immune to wall-clock NTP jumps,
 * with a deterministic {@link Fake} implementation for unit tests.
 */
public interface MonotonicClock {

    long nanoTime();

    default Duration elapsedSince(long startNanos) {
        return Duration.ofNanos(Math.max(0L, nanoTime() - startNanos));
    }

    static MonotonicClock system() {
        return System::nanoTime;
    }

    static Fake fake(long initialNanos) {
        return new Fake(initialNanos);
    }

    final class Fake implements MonotonicClock {
        private final AtomicLong nanos;

        public Fake(long initialNanos) {
            this.nanos = new AtomicLong(initialNanos);
        }

        @Override
        public long nanoTime() {
            return nanos.get();
        }

        public long advance(Duration duration) {
            Objects.requireNonNull(duration, "duration");
            if (duration.isNegative()) throw new IllegalArgumentException("Monotonic clock cannot move backwards");
            return nanos.addAndGet(duration.toNanos());
        }
    }
}
