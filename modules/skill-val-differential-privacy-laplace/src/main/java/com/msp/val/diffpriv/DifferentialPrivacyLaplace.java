package com.msp.val.diffpriv;

import java.util.Objects;
import java.util.Random;

/**
 * Pure Java Epsilon-Differential Privacy Laplace Mechanism with cumulative epsilon budget tracker.
 */
public final class DifferentialPrivacyLaplace {

    private final double totalEpsilonBudget;
    private final Random random;
    private double spentEpsilon;

    public DifferentialPrivacyLaplace(double totalEpsilonBudget, Random random) {
        if (totalEpsilonBudget <= 0.0 || !Double.isFinite(totalEpsilonBudget)) {
            throw new IllegalArgumentException("totalEpsilonBudget must be finite and > 0");
        }
        this.totalEpsilonBudget = totalEpsilonBudget;
        this.random = Objects.requireNonNull(random, "random");
    }

    public DifferentialPrivacyLaplace(double totalEpsilonBudget) {
        this(totalEpsilonBudget, new java.security.SecureRandom());
    }

    public synchronized double addLaplaceNoise(double trueValue, double sensitivity, double epsilon) {
        if (sensitivity < 0.0 || !Double.isFinite(sensitivity)) {
            throw new IllegalArgumentException("sensitivity must be finite and >= 0");
        }
        if (epsilon <= 0.0 || !Double.isFinite(epsilon)) {
            throw new IllegalArgumentException("epsilon must be finite and > 0");
        }
        if (spentEpsilon + epsilon > totalEpsilonBudget + 1e-12) {
            throw new IllegalStateException("Privacy budget exceeded (remaining=" + remainingBudget() + ")");
        }
        spentEpsilon += epsilon;
        if (sensitivity == 0.0) return trueValue;
        double scale = sensitivity / epsilon;
        return trueValue + sampleLaplace(scale);
    }

    public synchronized double remainingBudget() {
        return Math.max(0.0, totalEpsilonBudget - spentEpsilon);
    }

    private double sampleLaplace(double scale) {
        // u in (-0.5, 0.5), avoiding exact -0.5 or 0.5
        double u = (random.nextDouble() - 0.5) * 0.999999999999;
        return -scale * Math.signum(u) * Math.log(1.0 - 2.0 * Math.abs(u));
    }
}
