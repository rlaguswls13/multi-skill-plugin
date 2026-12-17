package com.msp.graph.graphexport;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure Java Graphviz DOT and Mermaid flowchart exporter for directed and undirected graphs.
 */
public final class GraphDotMermaidExporter {

    public record Edge(String from, String to, String label) {}

    private final boolean directed;
    private final Map<String, String> nodes = new LinkedHashMap<>();
    private final List<Edge> edges = new ArrayList<>();

    public GraphDotMermaidExporter(boolean directed) {
        this.directed = directed;
    }

    public GraphDotMermaidExporter addNode(String id, String label) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("node id blank");
        nodes.put(id, label == null ? id : label);
        return this;
    }

    public GraphDotMermaidExporter addEdge(String from, String to, String label) {
        if (from == null || from.isBlank() || to == null || to.isBlank()) {
            throw new IllegalArgumentException("edge endpoints must not be blank");
        }
        nodes.putIfAbsent(from, from);
        nodes.putIfAbsent(to, to);
        edges.add(new Edge(from, to, label));
        return this;
    }

    public String toGraphvizDot(String graphName) {
        String name = (graphName == null || graphName.isBlank()) ? "G" : graphName;
        StringBuilder sb = new StringBuilder();
        sb.append(directed ? "digraph " : "graph ").append(name).append(" {\n");
        String arrow = directed ? " -> " : " -- ";
        for (var e : nodes.entrySet()) {
            sb.append("  \"").append(esc(e.getKey())).append("\" [label=\"").append(esc(e.getValue())).append("\"];\n");
        }
        for (Edge edge : edges) {
            sb.append("  \"").append(esc(edge.from())).append('"').append(arrow).append('"').append(esc(edge.to())).append('"');
            if (edge.label() != null && !edge.label().isBlank()) {
                sb.append(" [label=\"").append(esc(edge.label())).append("\"]");
            }
            sb.append(";\n");
        }
        sb.append("}\n");
        return sb.toString();
    }

    public String toMermaidFlowchart(String direction) {
        String dir = (direction == null || direction.isBlank()) ? "TD" : direction;
        StringBuilder sb = new StringBuilder("flowchart ").append(dir).append('\n');
        String arrow = directed ? " --> " : " --- ";
        for (var e : nodes.entrySet()) {
            sb.append("  ").append(safeId(e.getKey())).append("[\"").append(esc(e.getValue())).append("\"]\n");
        }
        for (Edge edge : edges) {
            if (edge.label() != null && !edge.label().isBlank()) {
                String lblArrow = directed ? " -->|\"" + esc(edge.label()) + "\"| " : " ---|\"" + esc(edge.label()) + "\"| ";
                sb.append("  ").append(safeId(edge.from())).append(lblArrow).append(safeId(edge.to())).append('\n');
            } else {
                sb.append("  ").append(safeId(edge.from())).append(arrow).append(safeId(edge.to())).append('\n');
            }
        }
        return sb.toString();
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String safeId(String id) {
        return id.replaceAll("[^a-zA-Z0-9_]", "_");
    }
}
