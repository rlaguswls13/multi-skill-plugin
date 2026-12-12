package com.msp.test.propcheck;

/**
 * Immutable result of a property-based test execution, including the original failing input
 * and the minimal counterexample discovered by shrinking.
 *
 * @param <T> tested input type
 */
public record PropertyResult<T>(
        boolean passed,
        long seed,
        int trialsRun,
        int shrinkSteps,
        T originalCounterexample,
        T minimalCounterexample,
        Throwable failureCause
) {

    public String summary() {
        if (passed) {
            return "Property PASSED after " + trialsRun + " trials (seed=" + seed + ")";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Property FAILED on trial ").append(trialsRun)
                .append(" (seed=").append(seed).append(")")
                .append("\n  Original counterexample: ").append(originalCounterexample)
                .append("\n  Minimal counterexample : ").append(minimalCounterexample)
                .append("\n  Shrink steps           : ").append(shrinkSteps);
        if (failureCause != null) {
            sb.append("\n  Cause                  : ")
                    .append(failureCause.getClass().getSimpleName())
                    .append(": ")
                    .append(failureCause.getMessage());
        }
        return sb.toString();
    }
}
