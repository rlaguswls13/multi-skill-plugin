package com.msp.prob.divergence;

import java.util.Objects;

/**
 * Discrete probability distribution Kullback-Leibler (KL) and Jensen-Shannon (JS) divergence calculator.
 */
public final class KlJsDivergenceCalc {

    private static final double EPS = 1e-12;

    private KlJsDivergenceCalc() {
    }

    public static double[] normalize(double[] weights) {
        Objects.requireNonNull(weights, "weights must not be null");
        if (weights.length == 0) throw new IllegalArgumentException("weights must not be empty");
        double sum = 0.0;
        for (double w : weights) {
            if (w < 0) throw new IllegalArgumentException("Negative probability/weight: " + w);
            sum += w;
        }
        if (sum <= 0.0) throw new IllegalArgumentException("Sum of weights must be > 0");
        double[] out = new double[weights.length];
        for (int i = 0; i < weights.length; i++) out[i] = weights[i] / sum;
        return out;
    }

    public static double klDivergenceNats(double[] p, double[] q) {
        double[] pn = normalize(p);
        double[] qn = normalize(q);
        if (pn.length != qn.length) throw new IllegalArgumentException("Distributions must have equal length");
        double kl = 0.0;
        for (int i = 0; i < pn.length; i++) {
            if (pn[i] > 0.0) {
                double qi = Math.max(qn[i], EPS);
                kl += pn[i] * Math.log(pn[i] / qi);
            }
        }
        return kl;
    }

    public static double jsDivergenceBits(double[] p, double[] q) {
        double[] pn = normalize(p);
        double[] qn = normalize(q);
        if (pn.length != qn.length) throw new IllegalArgumentException("Distributions must have equal length");
        double[] m = new double[pn.length];
        for (int i = 0; i < pn.length; i++) m[i] = 0.5 * (pn[i] + qn[i]);
        double jsNats = 0.5 * klDivergenceNats(pn, m) + 0.5 * klDivergenceNats(qn, m);
        return jsNats / Math.log(2.0);
    }

    public static double jsDistanceBits(double[] p, double[] q) {
        return Math.sqrt(Math.max(0.0, jsDivergenceBits(p, q)));
    }
}
