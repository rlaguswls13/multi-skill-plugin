package com.msp.http.graphqlguard;

import java.util.List;
import java.util.Objects;

/**
 * Policy evaluation decision for a GraphQL query document.
 */
public record GraphQlGuardDecision(
        boolean allowed,
        List<String> violations,
        GraphQlQueryMetrics metrics
) {
    public GraphQlGuardDecision {
        violations = List.copyOf(Objects.requireNonNull(violations, "violations"));
        Objects.requireNonNull(metrics, "metrics");
    }

    public static GraphQlGuardDecision allow(GraphQlQueryMetrics metrics) {
        return new GraphQlGuardDecision(true, List.of(), metrics);
    }

    public static GraphQlGuardDecision reject(List<String> violations, GraphQlQueryMetrics metrics) {
        return new GraphQlGuardDecision(false, violations, metrics);
    }
}
