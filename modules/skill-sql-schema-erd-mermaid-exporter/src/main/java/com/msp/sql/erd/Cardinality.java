package com.msp.sql.erd;

/**
 * Crow's foot cardinality notation supported by Mermaid {@code erDiagram}.
 */
public enum Cardinality {
    ONE_TO_ONE("||--||"),
    ONE_TO_ZERO_OR_ONE("||--o|"),
    ONE_TO_MANY("||--|{"),
    ONE_TO_ZERO_OR_MORE("||--o{"),
    ZERO_OR_ONE_TO_MANY("|o--|{"),
    MANY_TO_MANY("}|--|{");

    private final String mermaidSyntax;

    Cardinality(String mermaidSyntax) {
        this.mermaidSyntax = mermaidSyntax;
    }

    public String mermaidSyntax() {
        return mermaidSyntax;
    }
}
