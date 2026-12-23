package com.msp.sys.shutdownorder;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Manages named shutdown hooks executed sequentially in ascending priority order
 * with per-hook exception isolation so one failing hook never blocks subsequent cleanup.
 */
public final class OrderedShutdownHookRunner {

    public record HookResult(String name, int order, boolean succeeded, Throwable error) {}

    private record Entry(String name, int order, int seq, Runnable action) {}

    private final List<Entry> entries = new ArrayList<>();
    private int seqCounter = 0;

    public synchronized OrderedShutdownHookRunner register(String name, int order, Runnable action) {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(action, "action must not be null");
        entries.add(new Entry(name, order, seqCounter++, action));
        return this;
    }

    public synchronized List<HookResult> runAll() {
        List<Entry> ordered = entries.stream()
                .sorted(Comparator.comparingInt(Entry::order).thenComparingInt(Entry::seq))
                .toList();
        List<HookResult> results = new ArrayList<>(ordered.size());
        for (Entry e : ordered) {
            try {
                e.action().run();
                results.add(new HookResult(e.name(), e.order(), true, null));
            } catch (Throwable t) {
                results.add(new HookResult(e.name(), e.order(), false, t));
            }
        }
        return List.copyOf(results);
    }

    public Thread createJvmShutdownThread() {
        return new Thread(this::runAll, "ordered-shutdown-runner");
    }
}
