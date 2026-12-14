package com.msp.graph.simanneal;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class SimulatedAnnealingOptimizerTest {

    @Test
    void minimizesQuadraticFunctionNearZero() {
        Random rng = new Random(42L);
        var res = SimulatedAnnealingOptimizer.minimize(
                10.0,
                x -> (x - 3.0) * (x - 3.0),
                x -> x + (rng.nextDouble() - 0.5),
                10.0,
                0.995,
                2000,
                rng);
        assertEquals(3.0, res.bestState(), 0.05);
        assertTrue(res.bestEnergy() < 0.01);
    }

    @Test
    void tracksIterationCount() {
        Random rng = new Random(1L);
        var res = SimulatedAnnealingOptimizer.minimize(5.0, x -> x * x, x -> x * 0.9, 5.0, 0.9, 50, rng);
        assertEquals(50, res.iterations());
        assertTrue(res.bestEnergy() < 25.0);
    }

    @Test
    void rejectsInvalidCoolingRate() {
        assertThrows(IllegalArgumentException.class, () ->
                SimulatedAnnealingOptimizer.minimize(1.0, x -> x, x -> x, 1.0, 1.0, 10, new Random()));
    }
}
