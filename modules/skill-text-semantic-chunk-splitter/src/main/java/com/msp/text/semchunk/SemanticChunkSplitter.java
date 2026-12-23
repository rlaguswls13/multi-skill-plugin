package com.msp.text.semchunk;

import java.util.*;

/**
 * Pure Java 21 boundary-aware semantic text chunk splitter (paragraph/sentence/overlap) for RAG pipelines.
 */
public final class SemanticChunkSplitter {

    public record TextChunk(int index, String content, int charLength) {}

    private SemanticChunkSplitter() {}

    public static List<TextChunk> split(String text, int maxChunkChars, int overlapChars) {
        if (maxChunkChars <= 0 || overlapChars < 0 || overlapChars >= maxChunkChars) {
            throw new IllegalArgumentException("Invalid chunk size or overlap");
        }
        if (text == null || text.isBlank()) return List.of();

        List<String> units = splitIntoUnits(text.trim(), maxChunkChars);
        List<TextChunk> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int idx = 0;

        for (String unit : units) {
            if (current.length() > 0 && current.length() + 1 + unit.length() > maxChunkChars) {
                String finalized = current.toString().trim();
                chunks.add(new TextChunk(idx++, finalized, finalized.length()));
                String overlap = overlapChars > 0 && finalized.length() > overlapChars
                        ? finalized.substring(finalized.length() - overlapChars).trim()
                        : "";
                current.setLength(0);
                if (!overlap.isEmpty()) current.append(overlap).append(' ');
            }
            if (current.length() > 0 && current.charAt(current.length() - 1) != ' ') current.append(' ');
            current.append(unit);
        }
        if (current.length() > 0) {
            String finalized = current.toString().trim();
            chunks.add(new TextChunk(idx, finalized, finalized.length()));
        }
        return chunks;
    }

    private static List<String> splitIntoUnits(String text, int maxChunkChars) {
        List<String> out = new ArrayList<>();
        for (String para : text.split("\\n\\s*\\n+")) {
            String p = para.trim();
            if (p.isEmpty()) continue;
            if (p.length() <= maxChunkChars) {
                out.add(p);
            } else {
                for (String sent : p.split("(?<=[.!?])\\s+")) {
                    String s = sent.trim();
                    if (s.length() <= maxChunkChars) {
                        out.add(s);
                    } else {
                        for (int i = 0; i < s.length(); i += maxChunkChars) {
                            out.add(s.substring(i, Math.min(s.length(), i + maxChunkChars)));
                        }
                    }
                }
            }
        }
        return out;
    }
}
