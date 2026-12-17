package com.msp.graph.genetic;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class GeneticAlgorithmLiteTest {

    @Test
    void evolvesOneMaxBitstringToOptimalFitness() {
        int len = 12;
        Random rng = new Random(42L);
        var res = GeneticAlgorithmLite.maximize(
                30, 50, 0.25, 2,
                () -> {
                    boolean[] bits = new boolean[len];
                    for (int i = 0; i < len; i++) bits[i] = rng.nextBoolean();
                    return bits;
                },
                bits -> {
                    int ones = 0;
                    for (boolean b : bits) if (b) ones++;
                    return ones;
                },
                (a, b) -> {
                    boolean[] c = new boolean[len];
                    int cut = rng.nextInt(len);
                    for (int i = 0; i < len; i++) c[i] = i < cut ? a[i] : b[i];
                    return c;
                },
                bits -> {
                    boolean[] m = bits.clone();
                    int idx = rng.nextInt(len);
                    m[idx] = !m[idx];
                    return m;
                },
                rng
        );
        assertEquals(12.0, res.bestFitness(), 1e-9);
    }

    @Test
    void tracksGenerationsRun() {
        Random rng = new Random(1L);
        var res = GeneticAlgorithmLite.maximize(4, 5, 0.1, 1, () -> 1, x -> x, (a, b) -> a, x -> x, rng);
        assertEquals(5, res.generationsRun());
    }

    @Test
    void validatesArguments() {
        Random rng = new Random(1L);
        assertThrows(IllegalArgumentException.class,
                () -> GeneticAlgorithmLite.maximize(1, 5, 0.1, 0, () -> 1, x -> x, (a, b) -> a, x -> x, rng));
    }
}
