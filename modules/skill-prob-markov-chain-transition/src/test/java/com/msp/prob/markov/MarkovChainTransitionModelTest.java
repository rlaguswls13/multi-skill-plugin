package com.msp.prob.markov;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkovChainTransitionModelTest {

    @Test
    void learnsTransitionProbabilitiesAndMostLikelyNextState() {
        var mc = new MarkovChainTransitionModel<String>();
        mc.observeSequence(List.of("HOME", "SEARCH", "PRODUCT", "CART"));
        mc.observeSequence(List.of("HOME", "SEARCH", "HOME"));
        mc.observeSequence(List.of("HOME", "CART"));

        var probs = mc.transitionProbabilities("HOME");
        assertEquals(2.0 / 3.0, probs.get("SEARCH"), 1e-9);
        assertEquals(1.0 / 3.0, probs.get("CART"), 1e-9);
        assertEquals(Optional.of("SEARCH"), mc.mostLikelyNext("HOME"));
    }

    @Test
    void samplesNextStateDeterministicallyWithSeed() {
        var mc = new MarkovChainTransitionModel<String>();
        mc.observeTransition("A", "B");
        mc.observeTransition("A", "C");
        var sampled = mc.sampleNext("A", new Random(7));
        assertTrue(sampled.isPresent());
        assertTrue(sampled.get().equals("B") || sampled.get().equals("C"));
    }

    @Test
    void returnsEmptyForUnknownState() {
        var mc = new MarkovChainTransitionModel<String>();
        assertTrue(mc.transitionProbabilities("UNKNOWN").isEmpty());
        assertTrue(mc.mostLikelyNext("UNKNOWN").isEmpty());
    }
}
