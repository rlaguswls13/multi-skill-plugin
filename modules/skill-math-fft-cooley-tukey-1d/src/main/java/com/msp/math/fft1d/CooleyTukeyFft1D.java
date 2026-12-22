package com.msp.math.fft1d;

import java.util.Objects;

/**
 * Iterative Radix-2 Cooley-Tukey 1D Fast Fourier Transform (FFT) and Inverse FFT (IFFT)
 * for signal frequency analysis on power-of-2 length inputs.
 */
public final class CooleyTukeyFft1D {

    public record Complex(double re, double im) {
        public double magnitude() {
            return Math.hypot(re, im);
        }
    }

    private CooleyTukeyFft1D() {}

    public static Complex[] fft(double[] realSignal) {
        Objects.requireNonNull(realSignal, "realSignal cannot be null");
        Complex[] c = new Complex[realSignal.length];
        for (int i = 0; i < realSignal.length; i++) {
            c[i] = new Complex(realSignal[i], 0.0);
        }
        return transform(c, false);
    }

    public static Complex[] ifft(Complex[] spectrum) {
        Objects.requireNonNull(spectrum, "spectrum cannot be null");
        return transform(spectrum, true);
    }

    public static double[] magnitudes(Complex[] spectrum) {
        double[] out = new double[spectrum.length];
        for (int i = 0; i < spectrum.length; i++) {
            out[i] = spectrum[i].magnitude();
        }
        return out;
    }

    private static Complex[] transform(Complex[] input, boolean inverse) {
        int n = input.length;
        if (n == 0 || (n & (n - 1)) != 0) {
            throw new IllegalArgumentException("FFT length must be a positive power of 2: " + n);
        }
        double[] re = new double[n];
        double[] im = new double[n];
        int bits = Integer.numberOfTrailingZeros(n);
        for (int i = 0; i < n; i++) {
            int rev = Integer.reverse(i) >>> (32 - bits);
            re[rev] = input[i].re();
            im[rev] = input[i].im();
        }

        for (int size = 2; size <= n; size <<= 1) {
            int half = size >>> 1;
            double angle = (inverse ? 2.0 : -2.0) * Math.PI / size;
            double wStepRe = Math.cos(angle);
            double wStepIm = Math.sin(angle);
            for (int start = 0; start < n; start += size) {
                double wRe = 1.0;
                double wIm = 0.0;
                for (int k = 0; k < half; k++) {
                    int even = start + k;
                    int odd = even + half;
                    double tRe = wRe * re[odd] - wIm * im[odd];
                    double tIm = wRe * im[odd] + wIm * re[odd];
                    re[odd] = re[even] - tRe;
                    im[odd] = im[even] - tIm;
                    re[even] += tRe;
                    im[even] += tIm;

                    double nextWRe = wRe * wStepRe - wIm * wStepIm;
                    wIm = wRe * wStepIm + wIm * wStepRe;
                    wRe = nextWRe;
                }
            }
        }
        Complex[] out = new Complex[n];
        double scale = inverse ? 1.0 / n : 1.0;
        for (int i = 0; i < n; i++) {
            out[i] = new Complex(re[i] * scale, im[i] * scale);
        }
        return out;
    }
}
