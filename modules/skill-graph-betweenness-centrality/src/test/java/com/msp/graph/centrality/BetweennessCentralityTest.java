package com.msp.graph.centrality;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BetweennessCentralityTest {

    @Test
    void computesExactCentralityOnStarGraph() {
        Map<String, List<String>> star = new LinkedHashMap<>();
        star.put("C", List.of("L1", "L2", "L3", "L4"));
        var scores = BetweennessCentrality.compute(star, true, false);
        assertEquals(6.0, scores.get("C"), 1e-9); // C(4,2) = 6 shortest paths pass through center
        assertEquals(0.0, scores.get("L1"), 1e-9);
    }

    @Test
    void computesNormalizedCentralityOnLineGraph() {
        Map<String, List<String>> line = new LinkedHashMap<>();
        line.put("A", List.of("B"));
        line.put("B", List.of("C"));
        var norm = BetweennessCentrality.compute(line, true, true);
        assertEquals(1.0, norm.get("B"), 1e-9);
        assertEquals(0.0, norm.get("A"), 1e-9);
        assertEquals(0.0, norm.get("C"), 1e-9);
    }

    @Test
    void handlesDirectedGraphAndEmptyGraph() {
        Map<String, List<String>> dir = new LinkedHashMap<>();
        dir.put("A", List.of("B"));
        dir.put("B", List.of("C"));
        var scores = BetweennessCentrality.compute(dir, false, false);
        assertEquals(1.0, scores.get("B"), 1e-9);
        assertTrue(BetweennessCentrality.compute(Map.of(), true, false).isEmpty());
    }
}
