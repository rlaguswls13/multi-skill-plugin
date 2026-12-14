package com.msp.graph.simanneal;

import java.util.Objects;
import java.util.Random;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/**
 * Generic Simulated Annealing minimization optimizer using geometric temperature cooling
 * and Metropolis-Hastings probabilistic acceptance.
 */
public final class SimulatedAnnealingOptimizer {

    public record Result<S>(S bestState, double bestEnergy, int iterations) {}

    private SimulatedAnnealingOptimizer() {}

    public static <S> Result<S> minimize(
            S initialState,
            ToDoubleFunction<S> energyFn,
            Function<S, S> neighborFn,
            double initialTemp,
            double coolingRate,
            int maxIterations,
            Random random) {
        Objects.requireNonNull(initialState, "initialState");
        Objects.requireNonNull(energyFn, "energyFn");
        Objects.requireNonNull(neighborFn, "neighborFn");
        Objects.requireNonNull(random, "random");
        if (initialTemp <= 0 || coolingRate <= 0 || coolingRate >= 1 || maxIterations <= 0) {
            throw new IllegalArgumentException("Invalid simulated annealing parameters");
        }

        S current = initialState;
        double currentEnergy = energyFn.applyAsDouble(current);
        S best = current;
        double bestEnergy = currentEnergy;
        double temp = initialTemp;

        for (int iter = 0; iter < maxIterations; iter++) {
            S candidate = neighborFn.apply(current);
            double candEnergy = energyFn.applyAsDouble(candidate);
            double delta = candEnergy - currentEnergy;
            if (delta < 0 || random.nextDouble() < Math.exp(-delta / Math.max(temp, 1e-12))) {
                current = candidate;
                currentEnergy = candEnergy;
                if (currentEnergy < bestEnergy) {
                    best = current;
                    bestEnergy = currentEnergy;
                }
            }
            temp *= coolingRate;
        }
        return new Result<>(best, bestEnergy, maxIterations);
    }
}
