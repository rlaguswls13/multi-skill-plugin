package com.msp.prob.wreservoir;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class WeightedReservoirSamplerTest {

    @Test
    void stronglyFavorsHighWeightItemsOverManyTrials() {
        int heavyWins = 0;
        Random rng = new Random(42L);
        for (int t = 0; t < 500; t++) {
            var sampler = new WeightedReservoirSampler<String>(1, rng);
            sampler.offer("light", 1.0);
            sampler.offer("heavy", 9.0);
            if ("heavy".equals(sampler.sample().get(0))) heavyWins++;
        }
        assertTrue(heavyWins > 400, "Expected heavy item to win ~90%, got " + heavyWins);
    }

    @Test
    void respectsReservoirCapacityAndSeenCount() {
        var sampler = new WeightedReservoirSampler<Integer>(3, new Random(1L));
        for (int i = 0; i < 20; i++) sampler.offer(i, i + 1.0);
        assertEquals(3, sampler.sample().size());
        assertEquals(20, sampler.seenCount());
    }

    @Test
    void rejectsInvalidCapacityOrWeight() {
        assertThrows(IllegalArgumentException.class, () -> new WeightedReservoirSampler<>(0, new Random()));
        var s = new WeightedReservoirSampler<String>(2, new Random());
        assertThrows(IllegalArgumentException.class, () -> s.offer("x", 0.0));
    }
}
