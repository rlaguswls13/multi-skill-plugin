package com.msp.conc.fallback;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.function.Predicate;

/**
 * Pure Java ordered fallback chain orchestrator.
 * Executes primary and fallback tiers in order, stopping at the first success
 * or immediately rethrowing non-recoverable exceptions.
 */
public final class FallbackChainOrchestrator<T> {

    public record Step<T>(String name, Callable<T> action) {}

    public record ExecutionOutcome<T>(String winningStep, T value, List<String> failedSteps) {
        public ExecutionOutcome {
            failedSteps = List.copyOf(failedSteps);
        }
    }

    private final List<Step<T>> steps = new ArrayList<>();
    private Predicate<Throwable> recoverablePredicate = t -> true;

    public FallbackChainOrchestrator<T> addStep(String name, Callable<T> action) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(action, "action");
        steps.add(new Step<>(name, action));
        return this;
    }

    public FallbackChainOrchestrator<T> recoverOn(Predicate<Throwable> predicate) {
        this.recoverablePredicate = Objects.requireNonNull(predicate, "predicate");
        return this;
    }

    public ExecutionOutcome<T> execute() throws Exception {
        if (steps.isEmpty()) {
            throw new IllegalStateException("Fallback chain has no steps");
        }
        List<String> failed = new ArrayList<>();
        Exception lastException = null;
        for (Step<T> step : steps) {
            try {
                T result = step.action().call();
                return new ExecutionOutcome<>(step.name(), result, failed);
            } catch (Exception ex) {
                if (!recoverablePredicate.test(ex)) {
                    throw ex;
                }
                failed.add(step.name());
                lastException = ex;
            }
        }
        throw lastException;
    }
}
