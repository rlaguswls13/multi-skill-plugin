package com.msp.dsl.mdbuilder;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Fluent GitHub-Flavored Markdown document builder with safe pipe/cell escaping,
 * headings, callout alerts, bullet lists, tables, and fenced code blocks.
 */
public final class MarkdownDocumentBuilder {

    private final StringBuilder sb = new StringBuilder();

    public MarkdownDocumentBuilder heading(int level, String text) {
        if (level < 1 || level > 6) {
            throw new IllegalArgumentException("Heading level must be 1..6");
        }
        Objects.requireNonNull(text, "text cannot be null");
        sb.append("#".repeat(level)).append(' ').append(text).append("\n\n");
        return this;
    }

    public MarkdownDocumentBuilder paragraph(String text) {
        Objects.requireNonNull(text, "text cannot be null");
        sb.append(text).append("\n\n");
        return this;
    }

    public MarkdownDocumentBuilder callout(String type, String message) {
        Objects.requireNonNull(type, "type cannot be null");
        Objects.requireNonNull(message, "message cannot be null");
        sb.append("> [!").append(type.toUpperCase()).append("]\n");
        for (String line : message.split("\\r?\\n")) {
            sb.append("> ").append(line).append('\n');
        }
        sb.append('\n');
        return this;
    }

    public MarkdownDocumentBuilder bulletList(List<String> items) {
        Objects.requireNonNull(items, "items cannot be null");
        for (String item : items) {
            sb.append("- ").append(item).append('\n');
        }
        sb.append('\n');
        return this;
    }

    public MarkdownDocumentBuilder table(List<String> headers, List<List<String>> rows) {
        Objects.requireNonNull(headers, "headers cannot be null");
        Objects.requireNonNull(rows, "rows cannot be null");
        sb.append("| ").append(headers.stream().map(MarkdownDocumentBuilder::escapeCell).collect(Collectors.joining(" | "))).append(" |\n");
        sb.append("| ").append(headers.stream().map(h -> "---").collect(Collectors.joining(" | "))).append(" |\n");
        for (List<String> row : rows) {
            sb.append("| ").append(row.stream().map(MarkdownDocumentBuilder::escapeCell).collect(Collectors.joining(" | "))).append(" |\n");
        }
        sb.append('\n');
        return this;
    }

    public MarkdownDocumentBuilder codeBlock(String language, String code) {
        sb.append("```").append(language == null ? "" : language).append('\n')
                .append(code == null ? "" : code).append("\n```\n\n");
        return this;
    }

    public String build() {
        return sb.toString().stripTrailing();
    }

    public static String escapeCell(String cell) {
        if (cell == null) return "";
        return cell.replace("|", "\\|").replace("\n", " ");
    }
}
