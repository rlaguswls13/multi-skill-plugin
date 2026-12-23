package com.msp.conc.pullstream;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Pure Java 21 demand-driven request(n) backpressure pull stream with map and filter operators.
 */
public final class ReactivePullStreamLite<T> {

    private final Iterator<T> source;
    private boolean exhausted;

    private ReactivePullStreamLite(Iterator<T> source) {
        this.source = Objects.requireNonNull(source, "source must not be null");
    }

    public static <T> ReactivePullStreamLite<T> fromIterable(Iterable<T> iterable) {
        return new ReactivePullStreamLite<>(iterable.iterator());
    }

    public <R> ReactivePullStreamLite<R> map(Function<? super T, ? extends R> mapper) {
        Objects.requireNonNull(mapper, "mapper must not be null");
        Iterator<T> upstream = this.source;
        return new ReactivePullStreamLite<>(new Iterator<>() {
            @Override public boolean hasNext() { return upstream.hasNext(); }
            @Override public R next() { return mapper.apply(upstream.next()); }
        });
    }

    public ReactivePullStreamLite<T> filter(Predicate<? super T> predicate) {
        Objects.requireNonNull(predicate, "predicate must not be null");
        Iterator<T> upstream = this.source;
        return new ReactivePullStreamLite<>(new Iterator<>() {
            private T nextItem;
            private boolean hasBuffered;

            @Override
            public boolean hasNext() {
                while (!hasBuffered && upstream.hasNext()) {
                    T cand = upstream.next();
                    if (predicate.test(cand)) {
                        nextItem = cand;
                        hasBuffered = true;
                    }
                }
                return hasBuffered;
            }

            @Override
            public T next() {
                if (!hasNext()) {
                    throw new java.util.NoSuchElementException();
                }
                hasBuffered = false;
                return nextItem;
            }
        });
    }

    public synchronized List<T> request(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("demand n must be positive");
        }
        List<T> batch = new ArrayList<>(n);
        while (batch.size() < n && source.hasNext()) {
            batch.add(source.next());
        }
        if (!source.hasNext()) {
            exhausted = true;
        }
        return List.copyOf(batch);
    }

    public synchronized boolean isExhausted() {
        return exhausted;
    }
}
