package com.msp.prob.thompson;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Bayesian Beta-Bernoulli Thompson Sampling multi-armed bandit selector.
 */
public final class ThompsonSamplingBandit {

    public record ArmState(String arm, double alpha, double beta) {
        public double posteriorMean() {
            return alpha / (alpha + beta);
        }
    }

    private final Map<String, double[]> params = new LinkedHashMap<>();
    private final Random random;

    public ThompsonSamplingBandit(List<String> arms, Random random) {
        Objects.requireNonNull(arms, "arms must not be null");
        if (arms.isEmpty()) throw new IllegalArgumentException("arms must not be empty");
        this.random = Objects.requireNonNull(random, "random must not be null");
        for (String arm : arms) {
            params.put(Objects.requireNonNull(arm), new double[]{1.0, 1.0}); // Beta(1,1) uniform prior
        }
    }

    public synchronized String selectArm() {
        String bestArm = null;
        double bestSample = -1.0;
        for (var e : params.entrySet()) {
            double s = sampleBeta(e.getValue()[0], e.getValue()[1]);
            if (s > bestSample) {
                bestSample = s;
                bestArm = e.getKey();
            }
        }
        return bestArm;
    }

    public synchronized void recordOutcome(String arm, boolean success) {
        double[] ab = params.get(arm);
        if (ab == null) throw new IllegalArgumentException("Unknown arm: " + arm);
        if (success) ab[0] += 1.0;
        else ab[1] += 1.0;
    }

    public synchronized Map<String, ArmState> snapshot() {
        Map<String, ArmState> out = new LinkedHashMap<>();
        params.forEach((k, v) -> out.put(k, new ArmState(k, v[0], v[1])));
        return Collections.unmodifiableMap(out);
    }

    private double sampleBeta(double alpha, double beta) {
        double x = sampleGamma(alpha);
        double y = sampleGamma(beta);
        return x / (x + y);
    }

    private double sampleGamma(double shape) {
        if (shape < 1.0) {
            return sampleGamma(shape + 1.0) * Math.pow(random.nextDouble(), 1.0 / shape);
        }
        double d = shape - 1.0 / 3.0;
        double c = 1.0 / Math.sqrt(9.0 * d);
        while (true) {
            double z = random.nextGaussian();
            double v = 1.0 + c * z;
            if (v <= 0) continue;
            v = v * v * v;
            double u = random.nextDouble();
            if (u < 1.0 - 0.0331 * z * z * z * z) return d * v;
            if (Math.log(u) < 0.5 * z * z + d * (1.0 - v + Math.log(v))) return d * v;
        }
    }
}
