package com.msp.conc.parallelsaga;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Pure Java 21 parallel-branch async Saga orchestrator with reverse-order compensation on failure.
 */
public final class AsyncParallelSagaRunner {

    public record SagaStep(String name, Callable<String> action, Runnable compensation) {
        public SagaStep {
            Objects.requireNonNull(name, "name must not be null");
            Objects.requireNonNull(action, "action must not be null");
            Objects.requireNonNull(compensation, "compensation must not be null");
        }
    }

    public record SagaResult(boolean succeeded, List<String> completedSteps, List<String> compensatedSteps, Throwable error) {
    }

    private AsyncParallelSagaRunner() {
    }

    public static SagaResult executeParallel(List<SagaStep> steps) {
        Objects.requireNonNull(steps, "steps must not be null");
        List<SagaStep> completed = Collections.synchronizedList(new ArrayList<>());
        Throwable firstError = null;
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<SagaStep>> futures = new ArrayList<>(steps.size());
            for (SagaStep step : steps) {
                futures.add(exec.submit(() -> {
                    step.action().call();
                    completed.add(step);
                    return step;
                }));
            }
            for (Future<SagaStep> f : futures) {
                try {
                    f.get();
                } catch (Exception e) {
                    if (firstError == null) {
                        firstError = e.getCause() != null ? e.getCause() : e;
                    }
                }
            }
        }
        List<String> completedNames = completed.stream().map(SagaStep::name).toList();
        if (firstError == null) {
            return new SagaResult(true, completedNames, List.of(), null);
        }
        List<String> compensated = new ArrayList<>();
        for (int i = completed.size() - 1; i >= 0; i--) {
            SagaStep s = completed.get(i);
            s.compensation().run();
            compensated.add(s.name());
        }
        return new SagaResult(false, completedNames, List.copyOf(compensated), firstError);
    }
}
