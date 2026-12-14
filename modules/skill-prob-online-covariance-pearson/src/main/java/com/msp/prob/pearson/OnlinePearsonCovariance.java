package com.msp.prob.pearson;

/**
 * Numerically stable single-pass (Welford/Pebay) online calculator for mean, variance,
 * sample covariance, and Pearson correlation coefficient {@code r in [-1, 1]}.
 */
public final class OnlinePearsonCovariance {

    private long count;
    private double meanX;
    private double meanY;
    private double m2X;
    private double m2Y;
    private double coMoment;

    public void add(double x, double y) {
        if (Double.isNaN(x) || Double.isNaN(y) || Double.isInfinite(x) || Double.isInfinite(y)) {
            throw new IllegalArgumentException("Inputs must be finite");
        }
        count++;
        double dx = x - meanX;
        meanX += dx / count;
        double dy = y - meanY;
        meanY += dy / count;
        double dx2 = x - meanX;
        double dy2 = y - meanY;
        m2X += dx * dx2;
        m2Y += dy * dy2;
        coMoment += dx * dy2;
    }

    public long count() { return count; }
    public double meanX() { return meanX; }
    public double meanY() { return meanY; }

    public double sampleCovariance() {
        return count < 2 ? 0.0 : coMoment / (count - 1);
    }

    public double pearsonCorrelation() {
        if (count < 2 || m2X == 0.0 || m2Y == 0.0) return 0.0;
        double r = coMoment / Math.sqrt(m2X * m2Y);
        return Math.max(-1.0, Math.min(1.0, r));
    }
}
