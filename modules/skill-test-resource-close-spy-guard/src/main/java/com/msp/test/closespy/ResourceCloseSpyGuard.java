package com.msp.test.closespy;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Tracks {@link AutoCloseable} resources in tests to detect unclosed resource leaks
 * and accidental double-close calls.
 */
public final class ResourceCloseSpyGuard {

    public static final class TrackedResource<T extends AutoCloseable> implements AutoCloseable {
        private final String label;
        private final T delegate;
        private final AtomicInteger closeCount = new AtomicInteger();

        TrackedResource(String label, T delegate) {
            this.label = label;
            this.delegate = delegate;
        }

        public T delegate() {
            return delegate;
        }

        public String label() {
            return label;
        }

        public int closeCount() {
            return closeCount.get();
        }

        public boolean isClosed() {
            return closeCount.get() > 0;
        }

        @Override
        public void close() throws Exception {
            closeCount.incrementAndGet();
            delegate.close();
        }
    }

    private final List<TrackedResource<?>> tracked = new CopyOnWriteArrayList<>();

    public <T extends AutoCloseable> TrackedResource<T> track(String label, T resource) {
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(resource, "resource must not be null");
        TrackedResource<T> wrapper = new TrackedResource<>(label, resource);
        tracked.add(wrapper);
        return wrapper;
    }

    public List<String> unclosedLabels() {
        return tracked.stream()
                .filter(r -> !r.isClosed())
                .map(TrackedResource::label)
                .toList();
    }

    public List<String> doubleClosedLabels() {
        return tracked.stream()
                .filter(r -> r.closeCount() > 1)
                .map(TrackedResource::label)
                .toList();
    }

    public void assertAllClosed() {
        List<String> unclosed = unclosedLabels();
        if (!unclosed.isEmpty()) {
            throw new AssertionError("Unclosed resources detected: " + unclosed);
        }
    }
}
