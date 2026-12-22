package com.msp.prob.bayesianab;

import java.util.Random;

/**
 * Bayesian Beta-Binomial A/B test evaluator computing posterior probability that treatment beats
 * control and expected conversion loss via deterministic Monte Carlo sampling from Beta posteriors.
 */
public final class BayesianBetaAbEvaluator {

    public record BayesianResult(
            double posteriorMeanControl,
            double posteriorMeanTreatment,
            double probTreatmentBeatsControl,
            double expectedLossChoosingTreatment,
            double expectedLossChoosingControl) {}

    private BayesianBetaAbEvaluator() {}

    public static BayesianResult evaluate(
            long controlSuccess, long controlTrials,
            long treatmentSuccess, long treatmentTrials) {
        return evaluate(controlSuccess, controlTrials, treatmentSuccess, treatmentTrials, 1.0, 1.0, 20_000, 42L);
    }

    public static BayesianResult evaluate(
            long controlSuccess, long controlTrials,
            long treatmentSuccess, long treatmentTrials,
            double priorAlpha, double priorBeta,
            int simulations, long seed) {
        if (controlSuccess < 0 || treatmentSuccess < 0
                || controlTrials < controlSuccess || treatmentTrials < treatmentSuccess) {
            throw new IllegalArgumentException("Invalid success/trial counts");
        }
        if (priorAlpha <= 0 || priorBeta <= 0 || simulations < 100) {
            throw new IllegalArgumentException("Invalid priors or simulation count");
        }
        double aC = priorAlpha + controlSuccess;
        double bC = priorBeta + (controlTrials - controlSuccess);
        double aT = priorAlpha + treatmentSuccess;
        double bT = priorBeta + (treatmentTrials - treatmentSuccess);

        Random rng = new Random(seed);
        int wins = 0;
        double lossChooseT = 0.0;
        double lossChooseC = 0.0;

        for (int i = 0; i < simulations; i++) {
            double pC = sampleBeta(rng, aC, bC);
            double pT = sampleBeta(rng, aT, bT);
            if (pT > pC) {
                wins++;
                lossChooseC += (pT - pC);
            } else {
                lossChooseT += (pC - pT);
            }
        }
        return new BayesianResult(
                aC / (aC + bC),
                aT / (aT + bT),
                (double) wins / simulations,
                lossChooseT / simulations,
                lossChooseC / simulations);
    }

    private static double sampleBeta(Random rng, double alpha, double beta) {
        double x = sampleGamma(rng, alpha);
        double y = sampleGamma(rng, beta);
        return x / (x + y);
    }

    private static double sampleGamma(Random rng, double shape) {
        if (shape < 1.0) {
            double u = rng.nextDouble();
            return sampleGamma(rng, shape + 1.0) * Math.pow(Math.max(u, 1e-12), 1.0 / shape);
        }
        double d = shape - 1.0 / 3.0;
        double c = 1.0 / Math.sqrt(9.0 * d);
        while (true) {
            double x = rng.nextGaussian();
            double v = 1.0 + c * x;
            if (v <= 0.0) {
                continue;
            }
            v = v * v * v;
            double u = rng.nextDouble();
            if (u < 1.0 - 0.0331 * (x * x) * (x * x)) {
                return d * v;
            }
            if (Math.log(Math.max(u, 1e-12)) < 0.5 * x * x + d * (1.0 - v + Math.log(v))) {
                return d * v;
            }
        }
    }
}
