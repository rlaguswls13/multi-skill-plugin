package com.msp.test.cdfplot;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure Java 21 API latency CDF percentile calculator and ASCII chart plotter.
 */
public final class LatencyCdfAsciiPlotter {

    private LatencyCdfAsciiPlotter() {
    }

    public static double percentile(double[] samplesMs, double p) {
        Objects.requireNonNull(samplesMs, "samplesMs must not be null");
        if (samplesMs.length == 0) {
            throw new IllegalArgumentException("samplesMs must not be empty");
        }
        if (p < 0.0 || p > 100.0) {
            throw new IllegalArgumentException("percentile must be in [0, 100]");
        }
        double[] copy = samplesMs.clone();
        Arrays.sort(copy);
        if (copy.length == 1) return copy[0];
        double rank = (p / 100.0) * (copy.length - 1);
        int lo = (int) Math.floor(rank);
        int hi = (int) Math.ceil(rank);
        double frac = rank - lo;
        return copy[lo] + frac * (copy[hi] - copy[lo]);
    }

    public static String renderAsciiCdf(double[] samplesMs, int barWidth) {
        Objects.requireNonNull(samplesMs, "samplesMs must not be null");
        if (samplesMs.length == 0 || barWidth <= 0) {
            throw new IllegalArgumentException("samplesMs non-empty and barWidth > 0 required");
        }
        double[] percentiles = {50, 75, 90, 95, 99, 100};
        StringBuilder sb = new StringBuilder();
        for (double p : percentiles) {
            double val = percentile(samplesMs, p);
            int filled = (int) Math.round((p / 100.0) * barWidth);
            sb.append(String.format(Locale.ROOT, "P%03.0f | %s %8.2f ms%n",
                    p, "#".repeat(filled) + ".".repeat(barWidth - filled), val));
        }
        return sb.toString();
    }
}
