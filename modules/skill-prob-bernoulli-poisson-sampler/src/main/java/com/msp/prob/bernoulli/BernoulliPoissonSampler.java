package com.msp.prob.bernoulli;

import java.util.Objects;
import java.util.Random;

/**
 * Provides Bernoulli inclusion sampling (fixed probability {@code p}) and Knuth Poisson
 * discrete event count sampling (expected rate {@code lambda}).
 */
public final class BernoulliPoissonSampler {

    private final Random random;

    public BernoulliPoissonSampler(Random random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    public boolean sampleBernoulli(double probability) {
        if (Double.isNaN(probability) || probability < 0.0 || probability > 1.0) {
            throw new IllegalArgumentException("probability must be in [0, 1]: " + probability);
        }
        if (probability == 0.0) return false;
        if (probability == 1.0) return true;
        return random.nextDouble() < probability;
    }

    public int samplePoisson(double lambda) {
        if (Double.isNaN(lambda) || lambda <= 0.0) {
            throw new IllegalArgumentException("lambda must be positive: " + lambda);
        }
        double limit = Math.exp(-lambda);
        int k = 0;
        double p = 1.0;
        do {
            k++;
            p *= random.nextDouble();
        } while (p > limit);
        return k - 1;
    }
}
