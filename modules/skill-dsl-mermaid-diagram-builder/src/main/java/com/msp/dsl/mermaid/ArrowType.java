package com.msp.dsl.mermaid;

/**
 * Message arrow syntax in a Mermaid sequenceDiagram.
 */
public enum ArrowType {
    SOLID_ARROW("->>"),
    DOTTED_ARROW("-->>"),
    SOLID_OPEN("->"),
    DOTTED_OPEN("-->"),
    SOLID_CROSS("-x"),
    DOTTED_CROSS("--x");

    private final String syntax;

    ArrowType(String syntax) {
        this.syntax = syntax;
    }

    public String syntax() {
        return syntax;
    }
}
