package com.msp.prob.ucb1;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Deterministic Upper Confidence Bound (UCB1) Multi-Armed Bandit selector computing
 * {@code mean_i + c * sqrt(ln(totalPulls) / pulls_i)} to balance exploration and exploitation.
 */
public final class Ucb1BanditSelector {

    public record ArmScore(String arm, long pulls, double meanReward, double ucbScore) {}

    private static final class MutableArm {
        long pulls;
        double totalReward;
        double mean() { return pulls == 0 ? 0.0 : totalReward / pulls; }
    }

    private final List<String> arms;
    private final Map<String, MutableArm> stats = new LinkedHashMap<>();
    private final double explorationFactor;
    private long totalPulls = 0;

    public Ucb1BanditSelector(List<String> arms) {
        this(arms, Math.sqrt(2.0));
    }

    public Ucb1BanditSelector(List<String> arms, double explorationFactor) {
        Objects.requireNonNull(arms, "arms cannot be null");
        if (arms.isEmpty()) {
            throw new IllegalArgumentException("arms cannot be empty");
        }
        if (explorationFactor <= 0.0) {
            throw new IllegalArgumentException("explorationFactor must be positive");
        }
        this.arms = List.copyOf(arms);
        for (String a : this.arms) {
            stats.put(Objects.requireNonNull(a, "arm cannot be null"), new MutableArm());
        }
        this.explorationFactor = explorationFactor;
    }

    public synchronized String selectArm() {
        for (String arm : arms) {
            if (stats.get(arm).pulls == 0) {
                return arm;
            }
        }
        String best = arms.get(0);
        double bestScore = scoreFor(stats.get(best));
        for (int i = 1; i < arms.size(); i++) {
            String arm = arms.get(i);
            double s = scoreFor(stats.get(arm));
            if (s > bestScore) {
                bestScore = s;
                best = arm;
            }
        }
        return best;
    }

    public synchronized void recordReward(String arm, double reward) {
        MutableArm st = stats.get(arm);
        if (st == null) {
            throw new IllegalArgumentException("Unknown arm: " + arm);
        }
        st.pulls++;
        st.totalReward += reward;
        totalPulls++;
    }

    public synchronized Map<String, ArmScore> scores() {
        Map<String, ArmScore> out = new LinkedHashMap<>();
        for (var e : stats.entrySet()) {
            MutableArm s = e.getValue();
            double sc = s.pulls == 0 ? Double.POSITIVE_INFINITY : scoreFor(s);
            out.put(e.getKey(), new ArmScore(e.getKey(), s.pulls, s.mean(), sc));
        }
        return Collections.unmodifiableMap(out);
    }

    private double scoreFor(MutableArm arm) {
        return arm.mean() + explorationFactor * Math.sqrt(Math.log(Math.max(1L, totalPulls)) / arm.pulls);
    }
}
