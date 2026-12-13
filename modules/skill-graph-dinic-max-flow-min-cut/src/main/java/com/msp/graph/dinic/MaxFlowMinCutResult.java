package com.msp.graph.dinic;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Result of Dinic's Maximum Flow &amp; Minimum Cut computation.
 *
 * @param maxFlow     maximum flow value from source to sink
 * @param edgeFlows   assigned flow for every original directed edge in insertion order
 * @param sourceSide  S-side vertices reachable from source in the final residual graph
 * @param sinkSide    T-side vertices unreachable from source in the final residual graph
 * @param minCutEdges saturated original edges crossing from {@code sourceSide} to {@code sinkSide}
 * @param <T>         vertex identifier type
 */
public record MaxFlowMinCutResult<T>(
        double maxFlow,
        List<FlowEdge<T>> edgeFlows,
        Set<T> sourceSide,
        Set<T> sinkSide,
        List<FlowEdge<T>> minCutEdges
) {
    public MaxFlowMinCutResult {
        Objects.requireNonNull(edgeFlows, "edgeFlows must not be null");
        Objects.requireNonNull(sourceSide, "sourceSide must not be null");
        Objects.requireNonNull(sinkSide, "sinkSide must not be null");
        Objects.requireNonNull(minCutEdges, "minCutEdges must not be null");
        edgeFlows = List.copyOf(edgeFlows);
        sourceSide = Collections.unmodifiableSet(new LinkedHashSet<>(sourceSide));
        sinkSide = Collections.unmodifiableSet(new LinkedHashSet<>(sinkSide));
        minCutEdges = List.copyOf(minCutEdges);
    }

    /**
     * Returns the total capacity of the minimum cut edges (equals {@code maxFlow} by the Max-Flow Min-Cut Theorem).
     */
    public double cutCapacity() {
        double sum = 0.0;
        for (FlowEdge<T> edge : minCutEdges) {
            sum += edge.capacity();
        }
        return sum;
    }
}
