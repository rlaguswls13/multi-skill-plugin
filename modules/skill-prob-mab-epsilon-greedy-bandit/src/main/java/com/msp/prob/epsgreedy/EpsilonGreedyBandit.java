package com.msp.prob.epsgreedy;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Multi-Armed Bandit Epsilon-Greedy selector balancing random exploration (probability {@code epsilon})
 * with greedy exploitation of the highest-mean-reward arm.
 */
public final class EpsilonGreedyBandit {

    public record ArmStat(String arm, long pulls, double totalReward, double meanReward) {}

    private static final class MutableStat {
        long pulls;
        double totalReward;
        double mean() { return pulls == 0 ? 0.0 : totalReward / pulls; }
    }

    private final List<String> arms;
    private final Map<String, MutableStat> stats = new LinkedHashMap<>();
    private final double epsilon;
    private final Random random;

    public EpsilonGreedyBandit(List<String> arms, double epsilon, Random random) {
        Objects.requireNonNull(arms, "arms cannot be null");
        if (arms.isEmpty()) {
            throw new IllegalArgumentException("arms cannot be empty");
        }
        if (epsilon < 0.0 || epsilon > 1.0) {
            throw new IllegalArgumentException("epsilon must be in [0, 1]");
        }
        this.arms = List.copyOf(arms);
        for (String arm : this.arms) {
            stats.put(Objects.requireNonNull(arm, "arm cannot be null"), new MutableStat());
        }
        this.epsilon = epsilon;
        this.random = Objects.requireNonNull(random, "random cannot be null");
    }

    public synchronized String selectArm() {
        if (random.nextDouble() < epsilon) {
            return arms.get(random.nextInt(arms.size()));
        }
        return bestArm();
    }

    public synchronized void recordReward(String arm, double reward) {
        MutableStat st = stats.get(arm);
        if (st == null) {
            throw new IllegalArgumentException("Unknown arm: " + arm);
        }
        st.pulls++;
        st.totalReward += reward;
    }

    public synchronized String bestArm() {
        String best = arms.get(0);
        double bestMean = stats.get(best).mean();
        for (String arm : arms) {
            double m = stats.get(arm).mean();
            if (m > bestMean) {
                bestMean = m;
                best = arm;
            }
        }
        return best;
    }

    public synchronized Map<String, ArmStat> snapshot() {
        Map<String, ArmStat> out = new LinkedHashMap<>();
        for (var e : stats.entrySet()) {
            MutableStat s = e.getValue();
            out.put(e.getKey(), new ArmStat(e.getKey(), s.pulls, s.totalReward, s.mean()));
        }
        return Collections.unmodifiableMap(out);
    }
}
