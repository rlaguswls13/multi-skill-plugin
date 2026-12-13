package com.msp.http.graphqlguard;

/**
 * Static structural metrics extracted from a GraphQL query document.
 */
public record GraphQlQueryMetrics(
        int maxDepth,
        int fieldCount,
        int aliasCount,
        int complexityCost,
        int operationCount,
        int fragmentCount
) {
    public static final GraphQlQueryMetrics EMPTY = new GraphQlQueryMetrics(0, 0, 0, 0, 0, 0);
}
