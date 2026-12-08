package com.msp.dsl.mermaid;

import java.util.regex.Pattern;

/**
 * Entry point for fluent Mermaid diagram generation with safe label quoting.
 */
public final class MermaidDiagramBuilder {

    private static final Pattern SAFE_ID_PATTERN = Pattern.compile("^[A-Za-z_][A-Za-z0-9_-]*$");

    private MermaidDiagramBuilder() {
    }

    public static FlowchartBuilder flowchart(FlowchartDirection direction) {
        return new FlowchartBuilder(direction);
    }

    public static FlowchartBuilder flowchartTd() {
        return new FlowchartBuilder(FlowchartDirection.TD);
    }

    public static FlowchartBuilder flowchartLr() {
        return new FlowchartBuilder(FlowchartDirection.LR);
    }

    public static SequenceDiagramBuilder sequenceDiagram() {
        return new SequenceDiagramBuilder();
    }

    /**
     * Safely quotes a flowchart node, edge, or subgraph label so parentheses, brackets,
     * pipes, quotes, and newlines never break Mermaid syntax.
     */
    public static String quoteLabel(String raw) {
        if (raw == null) {
            return "\"\"";
        }
        String escaped = raw
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace("\"", "#quot;")
                .replace("\n", "<br/>");
        return "\"" + escaped + "\"";
    }

    static String sanitizeInlineText(String raw) {
        if (raw == null) {
            return "";
        }
        return raw
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace("\n", "<br/>")
                .replace(";", "#59;");
    }

    static String validateId(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Mermaid identifier must not be null or blank");
        }
        String trimmed = id.trim();
        if (!SAFE_ID_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Invalid Mermaid identifier: '" + id + "'");
        }
        return trimmed;
    }
}
