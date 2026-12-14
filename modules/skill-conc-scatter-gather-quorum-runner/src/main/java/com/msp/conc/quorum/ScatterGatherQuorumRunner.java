package com.msp.conc.quorum;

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

/**
 * Scatter-Gather K-of-N Quorum runner on Java 21 Virtual Threads (Pure Java 21).
 */
public final class ScatterGatherQuorumRunner {

    public record QuorumResult<T>(boolean quorumMet, int requiredQuorum,
                                  List<T> successes, List<Throwable> failures) {
    }

    private ScatterGatherQuorumRunner() {
    }

    public static <T> QuorumResult<T> run(List<Callable<T>> tasks, int requiredQuorum, Duration timeout) {
        Objects.requireNonNull(tasks, "tasks");
        Objects.requireNonNull(timeout, "timeout");
        if (requiredQuorum < 1 || requiredQuorum > tasks.size()) {
            throw new IllegalArgumentException("requiredQuorum must be between 1 and " + tasks.size());
        }

        long deadlineNanos = System.nanoTime() + timeout.toNanos();
        List<T> successes = new ArrayList<>();
        List<Throwable> failures = new ArrayList<>();

        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletionService<T> cs = new ExecutorCompletionService<>(exec);
            List<Future<T>> futures = new ArrayList<>(tasks.size());
            for (Callable<T> t : tasks) {
                futures.add(cs.submit(Objects.requireNonNull(t, "task")));
            }
            try {
                int remainingTasks = tasks.size();
                while (remainingTasks > 0 && successes.size() < requiredQuorum) {
                    if (successes.size() + remainingTasks < requiredQuorum) {
                        break; // impossible to reach quorum
                    }
                    long remNanos = deadlineNanos - System.nanoTime();
                    if (remNanos <= 0) break;
                    Future<T> f = cs.poll(remNanos, TimeUnit.NANOSECONDS);
                    if (f == null) break;
                    remainingTasks--;
                    try {
                        successes.add(f.get());
                    } catch (ExecutionException ee) {
                        failures.add(ee.getCause());
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        failures.add(ie);
                        break;
                    }
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                failures.add(ie);
            } finally {
                for (Future<?> f : futures) {
                    f.cancel(true);
                }
            }
        }
        return new QuorumResult<>(successes.size() >= requiredQuorum, requiredQuorum,
                List.copyOf(successes), List.copyOf(failures));
    }
}
