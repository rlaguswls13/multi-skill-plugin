package com.msp.conc.scope;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Pure Java 21 Virtual-Thread structured concurrency coordinator supporting
 * fail-fast {@code invokeAllFailFast} and first-success {@code invokeAnyFirstSuccess} (zero preview flags required).
 */
public final class StructuredScopeCoordinator {

    private StructuredScopeCoordinator() {
    }

    public static <T> List<T> invokeAllFailFast(List<Callable<T>> tasks, Duration timeout) throws Exception {
        Objects.requireNonNull(tasks, "tasks");
        Objects.requireNonNull(timeout, "timeout");
        if (tasks.isEmpty()) return List.of();

        long deadlineNanos = System.nanoTime() + timeout.toNanos();
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            record Indexed<V>(int index, V value) {}
            CompletionService<Indexed<T>> cs = new ExecutorCompletionService<>(exec);
            List<Future<Indexed<T>>> futures = new ArrayList<>(tasks.size());
            for (int i = 0; i < tasks.size(); i++) {
                final int idx = i;
                Callable<T> task = Objects.requireNonNull(tasks.get(i), "task");
                futures.add(cs.submit(() -> new Indexed<>(idx, task.call())));
            }

            Object[] ordered = new Object[tasks.size()];
            try {
                for (int done = 0; done < tasks.size(); done++) {
                    long remaining = deadlineNanos - System.nanoTime();
                    if (remaining <= 0) {
                        throw new TimeoutException("Structured scope timed out after " + timeout.toMillis() + "ms");
                    }
                    Future<Indexed<T>> finished = cs.poll(remaining, TimeUnit.NANOSECONDS);
                    if (finished == null) {
                        throw new TimeoutException("Structured scope timed out after " + timeout.toMillis() + "ms");
                    }
                    Indexed<T> res = finished.get();
                    ordered[res.index()] = res.value();
                }
            } catch (Exception ex) {
                for (Future<?> f : futures) {
                    f.cancel(true);
                }
                if (ex instanceof ExecutionException ee && ee.getCause() instanceof Exception cause) {
                    throw cause;
                }
                throw ex;
            }

            List<T> out = new ArrayList<>(tasks.size());
            for (Object o : ordered) {
                @SuppressWarnings("unchecked")
                T v = (T) o;
                out.add(v);
            }
            return List.copyOf(out);
        }
    }

    public static <T> T invokeAnyFirstSuccess(List<Callable<T>> tasks, Duration timeout) throws Exception {
        Objects.requireNonNull(tasks, "tasks");
        Objects.requireNonNull(timeout, "timeout");
        if (tasks.isEmpty()) throw new IllegalArgumentException("tasks must not be empty");

        long deadlineNanos = System.nanoTime() + timeout.toNanos();
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletionService<T> cs = new ExecutorCompletionService<>(exec);
            List<Future<T>> futures = new ArrayList<>(tasks.size());
            for (Callable<T> task : tasks) {
                futures.add(cs.submit(Objects.requireNonNull(task, "task")));
            }
            Throwable lastError = null;
            try {
                for (int i = 0; i < tasks.size(); i++) {
                    long remaining = deadlineNanos - System.nanoTime();
                    if (remaining <= 0) {
                        throw new TimeoutException("First-success scope timed out");
                    }
                    Future<T> finished = cs.poll(remaining, TimeUnit.NANOSECONDS);
                    if (finished == null) {
                        throw new TimeoutException("First-success scope timed out");
                    }
                    try {
                        return finished.get();
                    } catch (ExecutionException ee) {
                        lastError = ee.getCause();
                    }
                }
                if (lastError instanceof Exception e) throw e;
                throw new IllegalStateException("All tasks failed", lastError);
            } finally {
                for (Future<?> f : futures) {
                    f.cancel(true);
                }
            }
        }
    }
}
