package com.msp.prob.bernoulli;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class BernoulliPoissonSamplerTest {

    @Test
    void bernoulliApproximatesConfiguredRate() {
        var sampler = new BernoulliPoissonSampler(new Random(42L));
        int hits = 0;
        for (int i = 0; i < 2000; i++) {
            if (sampler.sampleBernoulli(0.25)) hits++;
        }
        assertTrue(hits > 400 && hits < 600, "Expected ~500 hits, got " + hits);
        assertFalse(sampler.sampleBernoulli(0.0));
        assertTrue(sampler.sampleBernoulli(1.0));
    }

    @Test
    void poissonMeanApproximatesLambda() {
        var sampler = new BernoulliPoissonSampler(new Random(99L));
        long sum = 0;
        int n = 2000;
        for (int i = 0; i < n; i++) sum += sampler.samplePoisson(4.0);
        double mean = (double) sum / n;
        assertTrue(mean > 3.7 && mean < 4.3, "Expected mean ~4.0, got " + mean);
    }

    @Test
    void rejectsOutOfRangeParameters() {
        var sampler = new BernoulliPoissonSampler(new Random(1L));
        assertThrows(IllegalArgumentException.class, () -> sampler.sampleBernoulli(-0.1));
        assertThrows(IllegalArgumentException.class, () -> sampler.samplePoisson(0.0));
    }
}
