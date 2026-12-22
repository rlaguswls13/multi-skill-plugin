package com.msp.text.frontmatter;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Splits YAML ({@code ---}) or TOML ({@code +++}) frontmatter blocks from Markdown documents
 * and extracts key-value metadata along with the remaining body text.
 */
public final class MarkdownFrontmatterParser {

    public enum Format { NONE, YAML, TOML }

    public record ParsedDocument(Format format, Map<String, String> metadata, String body) {}

    private MarkdownFrontmatterParser() {}

    public static ParsedDocument parse(String markdown) {
        Objects.requireNonNull(markdown, "markdown cannot be null");
        String normalized = markdown.replace("\r\n", "\n");
        String delimiter;
        Format format;
        if (normalized.startsWith("---\n")) {
            delimiter = "---";
            format = Format.YAML;
        } else if (normalized.startsWith("+++\n")) {
            delimiter = "+++";
            format = Format.TOML;
        } else {
            return new ParsedDocument(Format.NONE, Map.of(), normalized);
        }

        int closeIdx = normalized.indexOf("\n" + delimiter + "\n", 4);
        int bodyStart;
        if (closeIdx >= 0) {
            bodyStart = closeIdx + delimiter.length() + 2;
        } else if (normalized.endsWith("\n" + delimiter)) {
            closeIdx = normalized.length() - delimiter.length() - 1;
            bodyStart = normalized.length();
        } else {
            return new ParsedDocument(Format.NONE, Map.of(), normalized);
        }

        String headerBlock = normalized.substring(4, closeIdx);
        String body = bodyStart < normalized.length() ? normalized.substring(bodyStart) : "";
        Map<String, String> meta = new LinkedHashMap<>();
        char sep = (format == Format.YAML) ? ':' : '=';

        for (String line : headerBlock.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            int idx = trimmed.indexOf(sep);
            if (idx > 0) {
                String k = trimmed.substring(0, idx).trim();
                String v = stripQuotes(trimmed.substring(idx + 1).trim());
                meta.put(k, v);
            }
        }
        return new ParsedDocument(format, Collections.unmodifiableMap(meta), body);
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }
}
