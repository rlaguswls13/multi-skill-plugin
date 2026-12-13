package com.msp.obs.mdcbridge;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;

/**
 * ThreadLocal-backed MDC context bridge with {@link AutoCloseable} scopes and propagation wrappers
 * for Java 21 Virtual Threads, {@link java.util.concurrent.CompletableFuture}, and {@link ExecutorService}.
 */
public final class MdcContextBridge {

    private static final ThreadLocal<MdcContext> CURRENT = new ThreadLocal<>();

    private MdcContextBridge() {
    }

    public static MdcContext current() {
        MdcContext ctx = CURRENT.get();
        return ctx == null ? MdcContext.empty() : ctx;
    }

    public static String get(String key) {
        return current().get(key);
    }

    public static void put(String key, String value) {
        set(current().with(key, value));
    }

    public static void remove(String key) {
        set(current().without(key));
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static MdcScope openScope(MdcContext context) {
        Objects.requireNonNull(context, "context must not be null");
        MdcContext previous = current();
        set(context);
        return new RestoringScope(previous);
    }

    public static MdcScope openScope(String key, String value) {
        return openScope(current().with(key, value));
    }

    public static MdcScope openScope(Map<String, String> entries) {
        return openScope(current().withAll(entries));
    }

    public static Runnable wrap(Runnable task) {
        Objects.requireNonNull(task, "task must not be null");
        MdcContext captured = current();
        return () -> {
            try (MdcScope ignored = openScope(captured)) {
                task.run();
            }
        };
    }

    public static <T> Callable<T> wrap(Callable<T> task) {
        Objects.requireNonNull(task, "task must not be null");
        MdcContext captured = current();
        return () -> {
            try (MdcScope ignored = openScope(captured)) {
                return task.call();
            }
        };
    }

    public static <T> Supplier<T> wrapSupplier(Supplier<T> supplier) {
        Objects.requireNonNull(supplier, "supplier must not be null");
        MdcContext captured = current();
        return () -> {
            try (MdcScope ignored = openScope(captured)) {
                return supplier.get();
            }
        };
    }

    public static Executor wrap(Executor executor) {
        Objects.requireNonNull(executor, "executor must not be null");
        return command -> executor.execute(wrap(command));
    }

    public static ExecutorService wrap(ExecutorService executorService) {
        Objects.requireNonNull(executorService, "executorService must not be null");
        if (executorService instanceof ContextPropagatingExecutorService) {
            return executorService;
        }
        return new ContextPropagatingExecutorService(executorService);
    }

    public static Thread startVirtualThread(Runnable task) {
        Objects.requireNonNull(task, "task must not be null");
        return Thread.ofVirtual().start(wrap(task));
    }

    private static void set(MdcContext context) {
        if (context == null || context.isEmpty()) {
            CURRENT.remove();
        } else {
            CURRENT.set(context);
        }
    }

    private static final class RestoringScope implements MdcScope {
        private final MdcContext previous;
        private boolean closed;

        private RestoringScope(MdcContext previous) {
            this.previous = previous;
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                set(previous);
            }
        }
    }
}
