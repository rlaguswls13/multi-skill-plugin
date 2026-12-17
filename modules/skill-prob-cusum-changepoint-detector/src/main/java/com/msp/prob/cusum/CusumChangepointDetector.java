package com.msp.prob.cusum;

/**
 * Pure Java Two-Sided Page CUSUM (Cumulative Sum) changepoint detector.
 * Detects sustained upward or downward mean shifts relative to a target baseline.
 */
public final class CusumChangepointDetector {

    public enum Direction { NONE, UPWARD_SHIFT, DOWNWARD_SHIFT }

    public record CusumDecision(double gPos, double gNeg, Direction direction) {
        public boolean detected() {
            return direction != Direction.NONE;
        }
    }

    private final double targetMean;
    private final double slackK;
    private final double thresholdH;
    private double gPos;
    private double gNeg;

    public CusumChangepointDetector(double targetMean, double slackK, double thresholdH) {
        if (slackK < 0.0) throw new IllegalArgumentException("slackK must be >= 0");
        if (thresholdH <= 0.0) throw new IllegalArgumentException("thresholdH must be > 0");
        this.targetMean = targetMean;
        this.slackK = slackK;
        this.thresholdH = thresholdH;
    }

    public CusumDecision update(double value) {
        gPos = Math.max(0.0, gPos + (value - targetMean - slackK));
        gNeg = Math.max(0.0, gNeg + (targetMean - value - slackK));

        Direction dir = Direction.NONE;
        if (gPos > thresholdH) {
            dir = Direction.UPWARD_SHIFT;
        } else if (gNeg > thresholdH) {
            dir = Direction.DOWNWARD_SHIFT;
        }
        return new CusumDecision(gPos, gNeg, dir);
    }

    public void reset() {
        gPos = 0.0;
        gNeg = 0.0;
    }
}
