package com.msp.conc.deadlockwatch;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Pure Java 21 ThreadMXBean deadlock detector with injectable detector supplier for deterministic testing.
 */
public final class ThreadDeadlockWatcher {

    public record DeadlockReport(boolean deadlockDetected, List<Long> threadIds, String summary) {
    }

    private final Supplier<long[]> deadlockedIdSupplier;

    public ThreadDeadlockWatcher(Supplier<long[]> deadlockedIdSupplier) {
        this.deadlockedIdSupplier = Objects.requireNonNull(deadlockedIdSupplier, "supplier must not be null");
    }

    public static ThreadDeadlockWatcher jvmDefault() {
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        return new ThreadDeadlockWatcher(bean::findDeadlockedThreads);
    }

    public DeadlockReport scanOnce() {
        long[] ids = deadlockedIdSupplier.get();
        if (ids == null || ids.length == 0) {
            return new DeadlockReport(false, List.of(), "No deadlocks detected");
        }
        List<Long> idList = Arrays.stream(ids).boxed().toList();
        return new DeadlockReport(true, idList, "Deadlock detected involving threads: " + idList);
    }

    public DeadlockReport scanAndNotify(Consumer<DeadlockReport> alertCallback) {
        Objects.requireNonNull(alertCallback, "alertCallback must not be null");
        DeadlockReport report = scanOnce();
        if (report.deadlockDetected()) {
            alertCallback.accept(report);
        }
        return report;
    }

    public static List<String> describeThreads(List<Long> threadIds) {
        ThreadMXBean bean = ManagementFactory.getThreadMXBean();
        long[] arr = threadIds.stream().mapToLong(Long::longValue).toArray();
        ThreadInfo[] infos = bean.getThreadInfo(arr, 4);
        return Arrays.stream(infos)
                .filter(Objects::nonNull)
                .map(ti -> ti.getThreadId() + ":" + ti.getThreadName() + " (" + ti.getThreadState() + ")")
                .toList();
    }
}
