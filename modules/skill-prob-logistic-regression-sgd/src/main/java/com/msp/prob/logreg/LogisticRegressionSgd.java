package com.msp.prob.logreg;

import java.util.Objects;

/**
 * Pure Java 21 online Stochastic Gradient Descent (SGD) binary logistic regression classifier.
 */
public final class LogisticRegressionSgd {

    private final double[] weights;
    private double bias;
    private final double learningRate;

    public LogisticRegressionSgd(int featureCount, double learningRate) {
        if (featureCount <= 0 || learningRate <= 0.0) {
            throw new IllegalArgumentException("featureCount and learningRate must be positive");
        }
        this.weights = new double[featureCount];
        this.learningRate = learningRate;
    }

    public void fit(double[] features, int label) {
        Objects.requireNonNull(features, "features must not be null");
        if (features.length != weights.length) {
            throw new IllegalArgumentException("Feature length mismatch");
        }
        double y = label > 0 ? 1.0 : 0.0;
        double p = predictProbability(features);
        double error = p - y;
        for (int i = 0; i < weights.length; i++) {
            weights[i] -= learningRate * error * features[i];
        }
        bias -= learningRate * error;
    }

    public double predictProbability(double[] features) {
        double z = bias;
        for (int i = 0; i < weights.length; i++) {
            z += weights[i] * features[i];
        }
        return sigmoid(z);
    }

    public int predictClass(double[] features, double threshold) {
        return predictProbability(features) >= threshold ? 1 : 0;
    }

    private static double sigmoid(double z) {
        if (z >= 0) {
            double ez = Math.exp(-z);
            return 1.0 / (1.0 + ez);
        }
        double ez = Math.exp(z);
        return ez / (1.0 + ez);
    }
}
