package com.msp.conc.phaserpipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Phaser;
import java.util.function.Function;

/**
 * Barrier-synchronized multi-stage parallel pipeline coordinated via Java Phaser.
 */
public final class PhaserStagePipeline<T> {

    private final List<Function<T, T>> stages = new ArrayList<>();

    public PhaserStagePipeline<T> addStage(Function<T, T> stage) {
        stages.add(Objects.requireNonNull(stage, "stage must not be null"));
        return this;
    }

    public List<T> executeAll(List<T> inputs) {
        Objects.requireNonNull(inputs, "inputs must not be null");
        if (inputs.isEmpty() || stages.isEmpty()) {
            return List.copyOf(inputs);
        }
        int n = inputs.size();
        Phaser phaser = new Phaser(n);
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<T>> futures = new ArrayList<>(n);
            for (T item : inputs) {
                Callable<T> task = () -> {
                    T current = item;
                    for (Function<T, T> stage : stages) {
                        current = stage.apply(current);
                        phaser.arriveAndAwaitAdvance();
                    }
                    return current;
                };
                futures.add(exec.submit(task));
            }
            List<T> results = new ArrayList<>(n);
            for (Future<T> f : futures) {
                results.add(f.get());
            }
            return List.copyOf(results);
        } catch (Exception e) {
            throw new IllegalStateException("Pipeline execution failed", e);
        }
    }
}
