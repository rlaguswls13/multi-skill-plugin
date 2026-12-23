package com.msp.prob.kalman1d;

/**
 * Pure Java 21 1D discrete Kalman filter for smoothing noisy sensor and metric streams.
 */
public final class KalmanFilter1DSmoother {

    private final double processNoiseQ;
    private final double measurementNoiseR;
    private double estimate;
    private double errorCovariance;

    public KalmanFilter1DSmoother(double processNoiseQ, double measurementNoiseR, double initialEstimate, double initialError) {
        if (processNoiseQ < 0.0 || measurementNoiseR <= 0.0 || initialError < 0.0) {
            throw new IllegalArgumentException("Invalid Kalman noise parameters");
        }
        this.processNoiseQ = processNoiseQ;
        this.measurementNoiseR = measurementNoiseR;
        this.estimate = initialEstimate;
        this.errorCovariance = initialError;
    }

    public double update(double measurement) {
        // Predict
        double predictedCov = errorCovariance + processNoiseQ;
        // Update
        double kalmanGain = predictedCov / (predictedCov + measurementNoiseR);
        estimate = estimate + kalmanGain * (measurement - estimate);
        errorCovariance = (1.0 - kalmanGain) * predictedCov;
        return estimate;
    }

    public double estimate() {
        return estimate;
    }

    public static double[] smoothSeries(double[] measurements, double q, double r) {
        if (measurements == null || measurements.length == 0) {
            return new double[0];
        }
        var kf = new KalmanFilter1DSmoother(q, r, measurements[0], 1.0);
        double[] out = new double[measurements.length];
        out[0] = measurements[0];
        for (int i = 1; i < measurements.length; i++) {
            out[i] = kf.update(measurements[i]);
        }
        return out;
    }
}
