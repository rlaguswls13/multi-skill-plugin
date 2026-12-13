package com.msp.sql.erd;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Pure Java 21 exporter that converts table and foreign-key metadata into valid
 * Mermaid {@code erDiagram} syntax.
 */
public final class MermaidErdExporter {

    private MermaidErdExporter() {
    }

    /**
     * Exports an {@link ErdSchema} into a Mermaid {@code erDiagram} string.
     * Validates that all relationship endpoints exist in the schema.
     */
    public static String export(ErdSchema schema) {
        Objects.requireNonNull(schema, "schema must not be null");
        return export(schema.tables(), schema.relationships());
    }

    /**
     * Exports tables and relationships into a Mermaid {@code erDiagram} string.
     */
    public static String export(List<ErdTable> tables, List<ErdRelationship> relationships) {
        if (tables == null || tables.isEmpty()) {
            throw new IllegalArgumentException("tables must not be empty");
        }
        List<ErdRelationship> rels = relationships == null ? List.of() : relationships;

        Set<String> tableNames = new LinkedHashSet<>();
        for (ErdTable table : tables) {
            if (!tableNames.add(table.name())) {
                throw new IllegalArgumentException("Duplicate table in ERD schema: " + table.name());
            }
        }

        for (ErdRelationship rel : rels) {
            if (!tableNames.contains(rel.fromTable())) {
                throw new IllegalArgumentException("Relationship references unknown fromTable: " + rel.fromTable());
            }
            if (!tableNames.contains(rel.toTable())) {
                throw new IllegalArgumentException("Relationship references unknown toTable: " + rel.toTable());
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("erDiagram\n");

        for (ErdTable table : tables) {
            sb.append("    ").append(sanitizeIdentifier(table.name())).append(" {\n");
            for (ErdColumn col : table.columns()) {
                sb.append("        ")
                        .append(sanitizeType(col.dataType()))
                        .append(' ')
                        .append(sanitizeIdentifier(col.name()));
                if (!col.markers().isEmpty()) {
                    String markers = col.markers().stream()
                            .map(Enum::name)
                            .collect(Collectors.joining(","));
                    sb.append(' ').append(markers);
                }
                if (col.comment() != null) {
                    sb.append(" \"").append(escapeComment(col.comment())).append('"');
                }
                sb.append('\n');
            }
            sb.append("    }\n");
        }

        for (ErdRelationship rel : rels) {
            sb.append("    ")
                    .append(sanitizeIdentifier(rel.fromTable()))
                    .append(' ')
                    .append(rel.cardinality().mermaidSyntax())
                    .append(' ')
                    .append(sanitizeIdentifier(rel.toTable()))
                    .append(" : \"")
                    .append(escapeComment(rel.label()))
                    .append("\"\n");
        }

        return sb.toString().stripTrailing();
    }

    private static String sanitizeIdentifier(String raw) {
        return raw.trim().replaceAll("[^A-Za-z0-9_\\-]", "_");
    }

    private static String sanitizeType(String rawType) {
        // Mermaid erDiagram attribute types cannot contain spaces or commas inside parentheses safely
        return rawType.trim()
                .replaceAll("\\s*,\\s*", "_")
                .replaceAll("\\s+", "_");
    }

    private static String escapeComment(String comment) {
        return comment.replace("\"", "'").replace('\n', ' ').replace('\r', ' ');
    }
}
