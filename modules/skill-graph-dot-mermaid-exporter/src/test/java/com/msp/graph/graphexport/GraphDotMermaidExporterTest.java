package com.msp.graph.graphexport;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GraphDotMermaidExporterTest {

    @Test
    void exportsDirectedGraphToDotAndMermaid() {
        var g = new GraphDotMermaidExporter(true)
                .addNode("api", "API Gateway")
                .addEdge("api", "db", "SQL");

        String dot = g.toGraphvizDot("Arch");
        assertTrue(dot.startsWith("digraph Arch {"));
        assertTrue(dot.contains("\"api\" -> \"db\" [label=\"SQL\"];"));

        String mmd = g.toMermaidFlowchart("LR");
        assertTrue(mmd.startsWith("flowchart LR"));
        assertTrue(mmd.contains("api -->|\"SQL\"| db"));
    }

    @Test
    void exportsUndirectedGraphWithUndirectedConnectors() {
        var g = new GraphDotMermaidExporter(false).addEdge("A", "B", null);
        assertTrue(g.toGraphvizDot("U").contains("\"A\" -- \"B\";"));
        assertTrue(g.toMermaidFlowchart("TD").contains("A --- B"));
    }

    @Test
    void rejectsBlankNodeOrEdgeEndpoints() {
        assertThrows(IllegalArgumentException.class, () -> new GraphDotMermaidExporter(true).addNode(" ", "x"));
        assertThrows(IllegalArgumentException.class, () -> new GraphDotMermaidExporter(true).addEdge("a", "", null));
    }
}
