package com.msp.prob.markov;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * First-order Markov Chain transition matrix learner supporting probability queries,
 * most-likely next-state prediction, and seeded stochastic sampling.
 */
public final class MarkovChainTransitionModel<S> {

    private final Map<S, Map<S, Long>> counts = new HashMap<>();

    public void observeSequence(List<S> sequence) {
        Objects.requireNonNull(sequence, "sequence must not be null");
        for (int i = 0; i < sequence.size() - 1; i++) {
            observeTransition(sequence.get(i), sequence.get(i + 1));
        }
    }

    public void observeTransition(S from, S to) {
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");
        counts.computeIfAbsent(from, k -> new LinkedHashMap<>()).merge(to, 1L, Long::sum);
    }

    public Map<S, Double> transitionProbabilities(S from) {
        Map<S, Long> nexts = counts.get(from);
        if (nexts == null || nexts.isEmpty()) {
            return Map.of();
        }
        long total = nexts.values().stream().mapToLong(Long::longValue).sum();
        Map<S, Double> probs = new LinkedHashMap<>();
        for (var e : nexts.entrySet()) {
            probs.put(e.getKey(), (double) e.getValue() / total);
        }
        return Map.copyOf(probs);
    }

    public Optional<S> mostLikelyNext(S from) {
        Map<S, Long> nexts = counts.get(from);
        if (nexts == null || nexts.isEmpty()) return Optional.empty();
        return nexts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey);
    }

    public Optional<S> sampleNext(S from, Random random) {
        Objects.requireNonNull(random, "random must not be null");
        Map<S, Long> nexts = counts.get(from);
        if (nexts == null || nexts.isEmpty()) return Optional.empty();
        long total = nexts.values().stream().mapToLong(Long::longValue).sum();
        long r = (long) (random.nextDouble() * total);
        long acc = 0L;
        S last = null;
        for (var e : nexts.entrySet()) {
            last = e.getKey();
            acc += e.getValue();
            if (r < acc) return Optional.of(last);
        }
        return Optional.ofNullable(last);
    }
}
