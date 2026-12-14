package com.msp.prob.p2quantile;

import java.util.Arrays;

/**
 * Jain &amp; Chlamtac P² O(1)-memory streaming quantile estimator (Pure Java 21).
 */
public final class P2QuantileEstimator {

    private final double p;
    private final double[] q = new double[5];
    private final int[] n = new int[5];
    private final double[] np = new double[5];
    private final double[] dn = new double[5];
    private long count = 0;

    public P2QuantileEstimator(double quantile) {
        if (quantile <= 0.0 || quantile >= 1.0) {
            throw new IllegalArgumentException("quantile must be strictly between 0 and 1");
        }
        this.p = quantile;
        this.dn[0] = 0.0;
        this.dn[1] = p / 2.0;
        this.dn[2] = p;
        this.dn[3] = (1.0 + p) / 2.0;
        this.dn[4] = 1.0;
    }

    public void add(double x) {
        if (Double.isNaN(x)) throw new IllegalArgumentException("NaN not supported");
        if (count < 5) {
            q[(int) count] = x;
            count++;
            if (count == 5) {
                Arrays.sort(q);
                for (int i = 0; i < 5; i++) n[i] = i + 1;
                np[0] = 1.0;
                np[1] = 1.0 + 2.0 * p;
                np[2] = 1.0 + 4.0 * p;
                np[3] = 3.0 + 2.0 * p;
                np[4] = 5.0;
            }
            return;
        }
        count++;

        int k;
        if (x < q[0]) {
            q[0] = x;
            k = 0;
        } else if (x < q[1]) {
            k = 0;
        } else if (x < q[2]) {
            k = 1;
        } else if (x < q[3]) {
            k = 2;
        } else if (x <= q[4]) {
            k = 3;
        } else {
            q[4] = x;
            k = 3;
        }

        for (int i = k + 1; i < 5; i++) n[i]++;
        for (int i = 0; i < 5; i++) np[i] += dn[i];

        for (int i = 1; i <= 3; i++) {
            double d = np[i] - n[i];
            if ((d >= 1.0 && n[i + 1] - n[i] > 1) || (d <= -1.0 && n[i - 1] - n[i] < -1)) {
                int sign = d >= 0 ? 1 : -1;
                double qNew = parabolic(i, sign);
                if (q[i - 1] < qNew && qNew < q[i + 1]) {
                    q[i] = qNew;
                } else {
                    q[i] = linear(i, sign);
                }
                n[i] += sign;
            }
        }
    }

    public double estimate() {
        if (count == 0) throw new IllegalStateException("No observations added");
        if (count < 5) {
            double[] copy = Arrays.copyOf(q, (int) count);
            Arrays.sort(copy);
            int idx = Math.min(copy.length - 1, Math.max(0, (int) Math.round(p * (copy.length - 1))));
            return copy[idx];
        }
        return q[2];
    }

    public long count() { return count; }
    public double quantile() { return p; }

    private double parabolic(int i, int d) {
        double a = (double) d / (n[i + 1] - n[i - 1]);
        double b = (n[i] - n[i - 1] + d) * (q[i + 1] - q[i]) / (n[i + 1] - n[i]);
        double c = (n[i + 1] - n[i] - d) * (q[i] - q[i - 1]) / (n[i] - n[i - 1]);
        return q[i] + a * (b + c);
    }

    private double linear(int i, int d) {
        return q[i] + d * (q[i + d] - q[i]) / (n[i + d] - n[i]);
    }
}
