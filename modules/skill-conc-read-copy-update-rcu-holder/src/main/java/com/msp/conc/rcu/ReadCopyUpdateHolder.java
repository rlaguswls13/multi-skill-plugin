package com.msp.conc.rcu;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;

/**
 * Pure Java Read-Copy-Update (RCU) immutable state holder.
 * Provides wait-free reads and atomic copy-on-write CAS updates with monotonically increasing epochs.
 */
public final class ReadCopyUpdateHolder<T> {

    public record Snapshot<T>(long epoch, T value) {}

    private final AtomicReference<Snapshot<T>> ref;

    public ReadCopyUpdateHolder(T initialValue) {
        Objects.requireNonNull(initialValue, "initialValue");
        this.ref = new AtomicReference<>(new Snapshot<>(0L, initialValue));
    }

    public T read() {
        return ref.get().value();
    }

    public Snapshot<T> readSnapshot() {
        return ref.get();
    }

    public Snapshot<T> update(UnaryOperator<T> copyAndMutate) {
        Objects.requireNonNull(copyAndMutate, "copyAndMutate");
        while (true) {
            Snapshot<T> current = ref.get();
            T nextVal = Objects.requireNonNull(copyAndMutate.apply(current.value()), "updater returned null");
            Snapshot<T> next = new Snapshot<>(current.epoch() + 1, nextVal);
            if (ref.compareAndSet(current, next)) {
                return next;
            }
        }
    }

    public boolean compareAndPublish(long expectedEpoch, T newValue) {
        Objects.requireNonNull(newValue, "newValue");
        Snapshot<T> current = ref.get();
        if (current.epoch() != expectedEpoch) {
            return false;
        }
        return ref.compareAndSet(current, new Snapshot<>(expectedEpoch + 1, newValue));
    }
}
