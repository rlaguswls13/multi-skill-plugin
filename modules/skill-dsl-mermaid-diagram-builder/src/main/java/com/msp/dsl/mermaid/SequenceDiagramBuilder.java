package com.msp.dsl.mermaid;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Fluent builder for Mermaid {@code sequenceDiagram} diagrams supporting participants, actors,
 * messages, activations, and notes.
 */
public final class SequenceDiagramBuilder {

    private static final String INDENT = "    ";
    private final List<String> lines = new ArrayList<>();

    SequenceDiagramBuilder() {
    }

    public SequenceDiagramBuilder participant(String id) {
        String validId = MermaidDiagramBuilder.validateId(id);
        lines.add(INDENT + "participant " + validId);
        return this;
    }

    public SequenceDiagramBuilder participant(String id, String alias) {
        String validId = MermaidDiagramBuilder.validateId(id);
        if (alias == null || alias.isBlank()) {
            return participant(validId);
        }
        lines.add(INDENT + "participant " + validId + " as " + MermaidDiagramBuilder.sanitizeInlineText(alias));
        return this;
    }

    public SequenceDiagramBuilder actor(String id) {
        String validId = MermaidDiagramBuilder.validateId(id);
        lines.add(INDENT + "actor " + validId);
        return this;
    }

    public SequenceDiagramBuilder actor(String id, String alias) {
        String validId = MermaidDiagramBuilder.validateId(id);
        if (alias == null || alias.isBlank()) {
            return actor(validId);
        }
        lines.add(INDENT + "actor " + validId + " as " + MermaidDiagramBuilder.sanitizeInlineText(alias));
        return this;
    }

    public SequenceDiagramBuilder message(String fromId, String toId, String text) {
        return message(fromId, toId, text, ArrowType.SOLID_ARROW);
    }

    public SequenceDiagramBuilder message(String fromId, String toId, String text, ArrowType arrowType) {
        String from = MermaidDiagramBuilder.validateId(fromId);
        String to = MermaidDiagramBuilder.validateId(toId);
        Objects.requireNonNull(arrowType, "ArrowType must not be null");
        String safeText = MermaidDiagramBuilder.sanitizeInlineText(text == null ? "" : text);
        lines.add(INDENT + from + arrowType.syntax() + to + ": " + safeText);
        return this;
    }

    public SequenceDiagramBuilder noteLeftOf(String participantId, String text) {
        String id = MermaidDiagramBuilder.validateId(participantId);
        lines.add(INDENT + "Note left of " + id + ": " + MermaidDiagramBuilder.sanitizeInlineText(text));
        return this;
    }

    public SequenceDiagramBuilder noteRightOf(String participantId, String text) {
        String id = MermaidDiagramBuilder.validateId(participantId);
        lines.add(INDENT + "Note right of " + id + ": " + MermaidDiagramBuilder.sanitizeInlineText(text));
        return this;
    }

    public SequenceDiagramBuilder noteOver(String participantId, String text) {
        String id = MermaidDiagramBuilder.validateId(participantId);
        lines.add(INDENT + "Note over " + id + ": " + MermaidDiagramBuilder.sanitizeInlineText(text));
        return this;
    }

    public SequenceDiagramBuilder noteOver(String fromId, String toId, String text) {
        String from = MermaidDiagramBuilder.validateId(fromId);
        String to = MermaidDiagramBuilder.validateId(toId);
        lines.add(INDENT + "Note over " + from + "," + to + ": " + MermaidDiagramBuilder.sanitizeInlineText(text));
        return this;
    }

    public SequenceDiagramBuilder activate(String participantId) {
        lines.add(INDENT + "activate " + MermaidDiagramBuilder.validateId(participantId));
        return this;
    }

    public SequenceDiagramBuilder deactivate(String participantId) {
        lines.add(INDENT + "deactivate " + MermaidDiagramBuilder.validateId(participantId));
        return this;
    }

    /**
     * Builds the raw Mermaid sequenceDiagram definition.
     */
    public String build() {
        StringBuilder sb = new StringBuilder("sequenceDiagram");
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
}
