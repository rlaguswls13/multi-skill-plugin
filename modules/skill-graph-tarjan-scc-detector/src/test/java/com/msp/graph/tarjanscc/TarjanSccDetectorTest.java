package com.msp.graph.tarjanscc;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TarjanSccDetectorTest {

    @Test
    void detectsMultipleDisjointStronglyConnectedComponents() {
        TarjanSccDetector<String> detector = new TarjanSccDetector<String>()
                .addEdge("A", "B")
                .addEdge("B", "C")
                .addEdge("C", "A")
                .addEdge("C", "D")
                .addEdge("D", "E")
                .addEdge("E", "D")
                .addEdge("E", "F");

        List<Set<String>> sccs = detector.findSccs();
        List<Set<String>> cyclic = detector.findCyclicComponents();

        assertEquals(3, sccs.size());
        assertTrue(sccs.contains(Set.of("A", "B", "C")));
        assertTrue(sccs.contains(Set.of("D", "E")));
        assertTrue(sccs.contains(Set.of("F")));

        assertEquals(2, cyclic.size());
        assertTrue(cyclic.contains(Set.of("A", "B", "C")));
        assertTrue(cyclic.contains(Set.of("D", "E")));
        assertTrue(detector.hasCycle());
    }

    @Test
    void identifiesSelfLoopAsCyclicComponent() {
        TarjanSccDetector<String> detector = new TarjanSccDetector<String>()
                .addEdge("svc-a", "svc-b")
                .addEdge("svc-b", "svc-b");

        List<Set<String>> cyclic = detector.findCyclicComponents();

        assertEquals(List.of(Set.of("svc-b")), cyclic);
        assertTrue(detector.hasCycle());
    }

    @Test
    void reportsNoCyclicComponentsForPureDag() {
        TarjanSccDetector<String> detector = TarjanSccDetector.fromAdjacency(Map.of(
                "api", List.of("service", "dto"),
                "service", List.of("repo"),
                "repo", List.of("db")
        ));

        assertEquals(5, detector.findSccs().size());
        assertTrue(detector.findCyclicComponents().isEmpty());
        assertFalse(detector.hasCycle());
    }

    @Test
    void handlesEmptyAndDisconnectedGraphs() {
        TarjanSccDetector<String> empty = new TarjanSccDetector<>();
        assertTrue(empty.findSccs().isEmpty());
        assertTrue(empty.findCyclicComponents().isEmpty());
        assertFalse(empty.hasCycle());

        TarjanSccDetector<String> isolated = new TarjanSccDetector<String>()
                .addNode("X")
                .addNode("Y");
        assertEquals(2, isolated.findSccs().size());
        assertTrue(isolated.findCyclicComponents().isEmpty());
    }

    @Test
    void handlesDeepGraphWithoutStackOverflow() {
        int count = 5_000;
        TarjanSccDetector<Integer> detector = new TarjanSccDetector<>();
        for (int i = 0; i < count - 1; i++) {
            detector.addEdge(i, i + 1);
        }
        detector.addEdge(count - 1, 0);

        List<Set<Integer>> cyclic = detector.findCyclicComponents();
        assertEquals(1, cyclic.size());
        assertEquals(count, cyclic.get(0).size());
    }

    @Test
    void rejectsNullInputs() {
        TarjanSccDetector<String> detector = new TarjanSccDetector<>();
        assertThrows(NullPointerException.class, () -> detector.addNode(null));
        assertThrows(NullPointerException.class, () -> detector.addEdge("A", null));
        assertThrows(NullPointerException.class, () -> TarjanSccDetector.fromAdjacency(null));
    }
}
