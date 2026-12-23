package com.msp.test.threadleak;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Captures live non-daemon threads before and after a test block to detect leaked threads.
 */
public final class ThreadLeakDetector {

    public record LeakReport(List<String> leakedThreadNames) {
        public boolean hasLeaks() {
            return !leakedThreadNames.isEmpty();
        }
    }

    private final Set<String> ignoredPrefixes;

    public ThreadLeakDetector(Set<String> ignoredPrefixes) {
        this.ignoredPrefixes = Set.copyOf(Objects.requireNonNull(ignoredPrefixes, "ignoredPrefixes must not be null"));
    }

    public static ThreadLeakDetector defaultDetector() {
        return new ThreadLeakDetector(Set.of("ForkJoinPool.", "Attach Listener", "Signal Dispatcher", "Reference Handler"));
    }

    public Set<Long> snapshotLiveNonDaemonIds() {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(t -> t.isAlive() && !t.isDaemon())
                .map(Thread::threadId)
                .collect(Collectors.toSet());
    }

    public LeakReport detectSince(Set<Long> baselineIds) {
        Objects.requireNonNull(baselineIds, "baselineIds must not be null");
        List<String> leaked = new ArrayList<>();
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            if (t.isAlive() && !t.isDaemon() && !baselineIds.contains(t.threadId()) && !isIgnored(t.getName())) {
                leaked.add(t.getName());
            }
        }
        return new LeakReport(List.copyOf(leaked));
    }

    public LeakReport check(Runnable action) {
        Objects.requireNonNull(action, "action must not be null");
        Set<Long> before = snapshotLiveNonDaemonIds();
        action.run();
        return detectSince(before);
    }

    private boolean isIgnored(String name) {
        if (name == null) return false;
        for (String prefix : ignoredPrefixes) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
