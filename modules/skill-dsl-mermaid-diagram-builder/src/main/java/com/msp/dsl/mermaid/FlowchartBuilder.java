package com.msp.dsl.mermaid;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Fluent builder for Mermaid {@code flowchart} diagrams supporting nodes, edges, labels, and nested subgraphs.
 */
public final class FlowchartBuilder {

    private final FlowchartDirection direction;
    private final List<String> lines = new ArrayList<>();
    private final int indentLevel;

    FlowchartBuilder(FlowchartDirection direction) {
        this(direction, 1);
    }

    private FlowchartBuilder(FlowchartDirection direction, int indentLevel) {
        this.direction = Objects.requireNonNull(direction, "Direction must not be null");
        this.indentLevel = indentLevel;
    }

    public FlowchartBuilder node(String id, String label) {
        return node(id, label, NodeShape.RECTANGLE);
    }

    public FlowchartBuilder node(String id, String label, NodeShape shape) {
        String validId = MermaidDiagramBuilder.validateId(id);
        Objects.requireNonNull(shape, "NodeShape must not be null");
        String quoted = MermaidDiagramBuilder.quoteLabel(label == null ? validId : label);
        lines.add(indent() + validId + shape.wrap(quoted));
        return this;
    }

    public FlowchartBuilder edge(String fromId, String toId) {
        return edge(fromId, toId, null, EdgeStyle.SOLID);
    }

    public FlowchartBuilder edge(String fromId, String toId, String label) {
        return edge(fromId, toId, label, EdgeStyle.SOLID);
    }

    public FlowchartBuilder edge(String fromId, String toId, String label, EdgeStyle style) {
        String from = MermaidDiagramBuilder.validateId(fromId);
        String to = MermaidDiagramBuilder.validateId(toId);
        Objects.requireNonNull(style, "EdgeStyle must not be null");
        if (label == null || label.isEmpty()) {
            lines.add(indent() + from + " " + style.syntax() + " " + to);
        } else {
            String quoted = MermaidDiagramBuilder.quoteLabel(label);
            lines.add(indent() + from + " " + style.syntax() + "|" + quoted + "| " + to);
        }
        return this;
    }

    public FlowchartBuilder subgraph(String id, String title, Consumer<FlowchartBuilder> body) {
        String validId = MermaidDiagramBuilder.validateId(id);
        Objects.requireNonNull(body, "Subgraph body consumer must not be null");
        String quotedTitle = MermaidDiagramBuilder.quoteLabel(title == null ? validId : title);
        lines.add(indent() + "subgraph " + validId + "[" + quotedTitle + "]");
        FlowchartBuilder nested = new FlowchartBuilder(direction, indentLevel + 1);
        body.accept(nested);
        lines.addAll(nested.lines);
        lines.add(indent() + "end");
        return this;
    }

    /**
     * Builds the raw Mermaid flowchart definition.
     */
    public String build() {
        StringBuilder sb = new StringBuilder();
        sb.append("flowchart ").append(direction.name());
        for (String line : lines) {
            sb.append('\n').append(line);
        }
        return sb.toString();
    }

    /**
     * Builds the diagram wrapped in a fenced Markdown {@code ```mermaid} code block.
     */
    public String buildMarkdown() {
        return "```mermaid\n" + build() + "\n```";
    }

    private String indent() {
        return "    ".repeat(indentLevel);
    }
}
