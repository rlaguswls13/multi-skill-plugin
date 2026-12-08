package com.msp.graph.toposort;

import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class KahnTopologicalSorterTest {

    @Test
    void performsDeterministicLexicographicalTieBreaking() {
        DirectedGraph<String> graph = new DirectedGraph<String>()
                .addEdge("B", "A")
                .addNode("C");

        TopologicalSortResult<String> result = KahnTopologicalSorter.sort(graph);

        assertTrue(result.acyclic());
        assertEquals(List.of("B", "A", "C"), result.order());
        assertEquals(List.of(List.of("B", "C"), List.of("A")), result.levels());
        assertTrue(result.cycleMembers().isEmpty());
    }

    @Test
    void groupsDependencyLevelsForParallelExecution() {
        DirectedGraph<String> graph = new DirectedGraph<String>()
                .addDependency("app", "service")
                .addDependency("app", "ui")
                .addDependency("service", "core")
                .addDependency("ui", "core")
                .addDependency("service", "auth")
                .addNode("docs");

        TopologicalSortResult<String> result = KahnTopologicalSorter.sort(graph);

        assertTrue(result.acyclic());
        assertEquals(List.of(
                List.of("auth", "core", "docs"),
                List.of("service", "ui"),
                List.of("app")
        ), result.levels());
        assertEquals(List.of("auth", "core", "docs", "service", "ui", "app"), result.order());
    }

    @Test
    void detectsSimpleCycleAndReportsAllCycleMembers() {
        DirectedGraph<String> graph = new DirectedGraph<String>()
                .addEdge("A", "B")
                .addEdge("B", "C")
                .addEdge("C", "A");

        TopologicalSortResult<String> result = KahnTopologicalSorter.sort(graph);

        assertFalse(result.acyclic());
        assertTrue(result.order().isEmpty());
        assertTrue(result.levels().isEmpty());
        assertEquals(Set.of("A", "B", "C"), result.cycleMembers());
    }

    @Test
    void excludesUpstreamAndDownstreamNonCycleNodesFromCycleMembers() {
        DirectedGraph<String> graph = new DirectedGraph<String>()
                .addEdge("Start", "A")
                .addEdge("A", "B")
                .addEdge("B", "A")
                .addEdge("B", "Downstream");

        TopologicalSortResult<String> result = KahnTopologicalSorter.sort(graph);

        assertFalse(result.acyclic());
        assertEquals(Set.of("A", "B"), result.cycleMembers());
    }

    @Test
    void detectsSelfLoopAsCycle() {
        DirectedGraph<String> graph = new DirectedGraph<String>()
                .addEdge("A", "B")
                .addEdge("B", "B");

        TopologicalSortResult<String> result = KahnTopologicalSorter.sort(graph);

        assertFalse(result.acyclic());
        assertEquals(Set.of("B"), result.cycleMembers());
    }

    @Test
    void handlesEmptyGraphAndCustomComparator() {
        TopologicalSortResult<String> empty = KahnTopologicalSorter.sort(new DirectedGraph<String>());
        assertTrue(empty.acyclic());
        assertTrue(empty.order().isEmpty());
        assertTrue(empty.levels().isEmpty());

        DirectedGraph<String> graph = new DirectedGraph<String>()
                .addNode("A")
                .addNode("B")
                .addNode("C");
        TopologicalSortResult<String> reversed = KahnTopologicalSorter.sort(graph, Comparator.reverseOrder());
        assertTrue(reversed.acyclic());
        assertEquals(List.of("C", "B", "A"), reversed.order());
    }
}
