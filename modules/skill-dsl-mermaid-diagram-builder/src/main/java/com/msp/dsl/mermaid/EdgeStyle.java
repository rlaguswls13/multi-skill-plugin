package com.msp.dsl.mermaid;

/**
 * Edge line style in a Mermaid flowchart.
 */
public enum EdgeStyle {
    SOLID("-->"),
    DOTTED("-.->"),
    THICK("==>");

    private final String syntax;

    EdgeStyle(String syntax) {
        this.syntax = syntax;
    }

    public String syntax() {
        return syntax;
    }
}
