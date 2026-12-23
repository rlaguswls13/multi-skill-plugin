package com.msp.obs.budgetgate;

/**
 * SLO error-budget deployment policy gate determining ALLOW, WARN, or FREEZE based on remaining budget & burn rate.
 */
public final class ErrorBudgetPolicyGate {

    public enum Decision { ALLOW, WARN, FREEZE }

    public record Evaluation(Decision decision, double remainingBudgetRatio, double burnRate, String reason) {
    }

    private final double sloTarget;
    private final double warnRemainingThreshold;
    private final double freezeRemainingThreshold;
    private final double maxAllowedBurnRate;

    public ErrorBudgetPolicyGate(
            double sloTarget,
            double warnRemainingThreshold,
            double freezeRemainingThreshold,
            double maxAllowedBurnRate
    ) {
        if (sloTarget <= 0.0 || sloTarget >= 1.0) {
            throw new IllegalArgumentException("sloTarget must be in (0, 1): " + sloTarget);
        }
        this.sloTarget = sloTarget;
        this.warnRemainingThreshold = warnRemainingThreshold;
        this.freezeRemainingThreshold = freezeRemainingThreshold;
        this.maxAllowedBurnRate = maxAllowedBurnRate;
    }

    public Evaluation evaluate(long totalRequests, long failedRequests, double currentBurnRate) {
        if (totalRequests <= 0) {
            return new Evaluation(Decision.ALLOW, 1.0, currentBurnRate, "No traffic in window");
        }
        double allowedErrorRatio = 1.0 - sloTarget;
        double actualErrorRatio = (double) failedRequests / totalRequests;
        double consumed = actualErrorRatio / allowedErrorRatio;
        double remaining = Math.max(0.0, 1.0 - consumed);

        if (remaining <= freezeRemainingThreshold || currentBurnRate >= maxAllowedBurnRate) {
            return new Evaluation(Decision.FREEZE, remaining, currentBurnRate,
                    "Error budget exhausted or burn rate exceeded");
        }
        if (remaining <= warnRemainingThreshold) {
            return new Evaluation(Decision.WARN, remaining, currentBurnRate,
                    "Error budget below warning threshold");
        }
        return new Evaluation(Decision.ALLOW, remaining, currentBurnRate, "Error budget healthy");
    }
}
