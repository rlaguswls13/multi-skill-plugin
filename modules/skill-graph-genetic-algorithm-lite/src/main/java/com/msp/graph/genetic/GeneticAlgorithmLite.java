package com.msp.graph.genetic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

/**
 * Pure Java Generic Genetic Algorithm optimizer (maximization) with elitism and tournament selection.
 */
public final class GeneticAlgorithmLite {

    public record EvolutionResult<G>(G bestGenome, double bestFitness, int generationsRun) {}

    private GeneticAlgorithmLite() {
    }

    public static <G> EvolutionResult<G> maximize(
            int populationSize,
            int generations,
            double mutationRate,
            int eliteCount,
            Supplier<G> randomGenome,
            ToDoubleFunction<G> fitnessFn,
            BiFunction<G, G, G> crossoverFn,
            Function<G, G> mutateFn,
            Random random
    ) {
        if (populationSize < 2) throw new IllegalArgumentException("populationSize must be >= 2");
        if (generations <= 0) throw new IllegalArgumentException("generations must be > 0");
        if (eliteCount < 0 || eliteCount >= populationSize) throw new IllegalArgumentException("Invalid eliteCount");
        Objects.requireNonNull(randomGenome, "randomGenome");
        Objects.requireNonNull(fitnessFn, "fitnessFn");
        Objects.requireNonNull(crossoverFn, "crossoverFn");
        Objects.requireNonNull(mutateFn, "mutateFn");
        Objects.requireNonNull(random, "random");

        record Individual<G>(G genome, double fitness) {}

        List<Individual<G>> pop = new ArrayList<>(populationSize);
        for (int i = 0; i < populationSize; i++) {
            G g = randomGenome.get();
            pop.add(new Individual<>(g, fitnessFn.applyAsDouble(g)));
        }

        for (int gen = 0; gen < generations; gen++) {
            pop.sort(Comparator.comparingDouble(Individual<G>::fitness).reversed());
            List<Individual<G>> next = new ArrayList<>(populationSize);
            for (int e = 0; e < eliteCount; e++) {
                next.add(pop.get(e));
            }
            while (next.size() < populationSize) {
                Individual<G> p1 = tournament(pop, random);
                Individual<G> p2 = tournament(pop, random);
                G child = crossoverFn.apply(p1.genome(), p2.genome());
                if (random.nextDouble() < mutationRate) {
                    child = mutateFn.apply(child);
                }
                next.add(new Individual<>(child, fitnessFn.applyAsDouble(child)));
            }
            pop = next;
        }
        pop.sort(Comparator.comparingDouble(Individual<G>::fitness).reversed());
        Individual<G> best = pop.get(0);
        return new EvolutionResult<>(best.genome(), best.fitness(), generations);
    }

    private static <T> T tournament(List<T> sortedPop, Random random) {
        int a = random.nextInt(sortedPop.size());
        int b = random.nextInt(sortedPop.size());
        return a <= b ? sortedPop.get(a) : sortedPop.get(b);
    }
}
