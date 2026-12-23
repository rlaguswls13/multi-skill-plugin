package com.msp.math.savgol;

import java.util.Objects;

/**
 * Pure Java 21 Savitzky-Golay cubic polynomial signal smoother (5-point and 7-point windows).
 */
public final class SavitzkyGolaySmoother {

    private static final double[] COEFF_5 = {-3, 12, 17, 12, -3};
    private static final double NORM_5 = 35.0;

    private static final double[] COEFF_7 = {-2, 3, 6, 7, 6, 3, -2};
    private static final double NORM_7 = 21.0;

    private SavitzkyGolaySmoother() {
    }

    public static double[] smooth5(double[] signal) {
        return convolve(signal, COEFF_5, NORM_5);
    }

    public static double[] smooth7(double[] signal) {
        return convolve(signal, COEFF_7, NORM_7);
    }

    private static double[] convolve(double[] signal, double[] coeffs, double norm) {
        Objects.requireNonNull(signal, "signal must not be null");
        if (signal.length < coeffs.length) {
            return signal.clone();
        }
        int half = coeffs.length / 2;
        double[] out = signal.clone();
        for (int i = half; i < signal.length - half; i++) {
            double acc = 0.0;
            for (int k = -half; k <= half; k++) {
                acc += coeffs[k + half] * signal[i + k];
            }
            out[i] = acc / norm;
        }
        return out;
    }
}
