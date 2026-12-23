package com.msp.prob.wasserstein;

import java.util.Arrays;
import java.util.Objects;

/**
 * Exact 1D Wasserstein-1 (Earth Mover's Distance) between empirical sample arrays.
 */
public final class Wasserstein1dDistanceCalc {

    private Wasserstein1dDistanceCalc() {
    }

    public static double distance(double[] uValues, double[] vValues) {
        Objects.requireNonNull(uValues, "uValues must not be null");
        Objects.requireNonNull(vValues, "vValues must not be null");
        if (uValues.length == 0 || vValues.length == 0) {
            throw new IllegalArgumentException("Sample arrays must not be empty");
        }
        double[] u = uValues.clone();
        double[] v = vValues.clone();
        Arrays.sort(u);
        Arrays.sort(v);

        double[] all = new double[u.length + v.length];
        System.arraycopy(u, 0, all, 0, u.length);
        System.arraycopy(v, 0, all, u.length, v.length);
        Arrays.sort(all);

        double emd = 0.0;
        int iu = 0;
        int iv = 0;
        for (int i = 0; i < all.length - 1; i++) {
            double x = all[i];
            double next = all[i + 1];
            while (iu < u.length && u[iu] <= x) iu++;
            while (iv < v.length && v[iv] <= x) iv++;
            double cdfU = (double) iu / u.length;
            double cdfV = (double) iv / v.length;
            emd += Math.abs(cdfU - cdfV) * (next - x);
        }
        return emd;
    }
}
