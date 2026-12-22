package com.msp.fmt.mdtable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * GitHub Flavored Markdown (GFM) pipe table parser extracting column headers, column alignments,
 * and structured row maps while handling escaped pipes ({@code \|}).
 */
public final class MarkdownTableParser {

    public enum Alignment { LEFT, CENTER, RIGHT, DEFAULT }

    public record ParsedTable(List<String> headers, List<Alignment> alignments, List<Map<String, String>> rows) {}

    private MarkdownTableParser() {}

    public static ParsedTable parse(String markdownTable) {
        Objects.requireNonNull(markdownTable, "markdownTable cannot be null");
        List<String> lines = markdownTable.replace("\r\n", "\n").lines()
                .map(String::trim)
                .filter(l -> !l.isEmpty() && l.contains("|"))
                .toList();
        if (lines.size() < 2) {
            throw new IllegalArgumentException("Markdown table requires at least header and separator lines");
        }
        List<String> headers = splitRow(lines.get(0));
        List<String> sepCells = splitRow(lines.get(1));
        if (sepCells.size() != headers.size() || !sepCells.stream().allMatch(c -> c.matches(":?-{2,}:?"))) {
            throw new IllegalArgumentException("Invalid GFM table separator line: " + lines.get(1));
        }
        List<Alignment> alignments = sepCells.stream().map(MarkdownTableParser::parseAlignment).toList();
        List<Map<String, String>> rows = new ArrayList<>();
        for (int i = 2; i < lines.size(); i++) {
            List<String> cells = splitRow(lines.get(i));
            Map<String, String> row = new LinkedHashMap<>();
            for (int c = 0; c < headers.size(); c++) {
                row.put(headers.get(c), c < cells.size() ? cells.get(c) : "");
            }
            rows.add(Collections.unmodifiableMap(row));
        }
        return new ParsedTable(List.copyOf(headers), List.copyOf(alignments), List.copyOf(rows));
    }

    private static Alignment parseAlignment(String sep) {
        boolean left = sep.startsWith(":");
        boolean right = sep.endsWith(":");
        if (left && right) return Alignment.CENTER;
        if (left) return Alignment.LEFT;
        if (right) return Alignment.RIGHT;
        return Alignment.DEFAULT;
    }

    private static List<String> splitRow(String line) {
        String s = line;
        if (s.startsWith("|")) s = s.substring(1);
        if (s.endsWith("|") && !s.endsWith("\\|")) s = s.substring(0, s.length() - 1);
        List<String> cells = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\\' && i + 1 < s.length() && s.charAt(i + 1) == '|') {
                cur.append('|');
                i++;
            } else if (ch == '|') {
                cells.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        cells.add(cur.toString().trim());
        return cells;
    }
}
