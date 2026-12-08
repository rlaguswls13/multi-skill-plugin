package com.msp.dsl.mermaid;

/**
 * Supported Mermaid flowchart node shapes with their opening/closing delimiters.
 */
public enum NodeShape {
    RECTANGLE("[", "]"),
    ROUNDED("(", ")"),
    STADIUM("([", "])"),
    DIAMOND("{", "}"),
    CYLINDER("[(", ")]"),
    CIRCLE("((", "))");

    private final String open;
    private final String close;

    NodeShape(String open, String close) {
        this.open = open;
        this.close = close;
    }

    public String wrap(String quotedLabel) {
        return open + quotedLabel + close;
    }
}
