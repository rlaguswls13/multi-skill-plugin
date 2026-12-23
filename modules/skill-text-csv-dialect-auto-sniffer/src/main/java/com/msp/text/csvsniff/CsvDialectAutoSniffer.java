package com.msp.text.csvsniff;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Automatically infers CSV/TSV delimiter (comma, semicolon, tab, pipe), quote char, and header row presence.
 */
public final class CsvDialectAutoSniffer {

    public record CsvDialect(char delimiter, char quoteChar, boolean hasHeader, int columnCount) {
    }

    private static final char[] CANDIDATE_DELIMITERS = {',', ';', '\t', '|'};

    private CsvDialectAutoSniffer() {
    }

    public static CsvDialect sniff(String sample) {
        Objects.requireNonNull(sample, "sample must not be null");
        List<String> lines = Arrays.stream(sample.split("\\R"))
                .map(String::trim)
                .filter(l -> !l.isEmpty())
                .limit(20)
                .toList();
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("Sample contains no non-empty lines");
        }

        char quote = detectQuote(lines);
        char bestDelim = ',';
        double bestScore = -1.0;
        int bestCols = 1;

        for (char d : CANDIDATE_DELIMITERS) {
            int[] counts = new int[lines.size()];
            int sum = 0;
            for (int i = 0; i < lines.size(); i++) {
                counts[i] = countFields(lines.get(i), d, quote);
                sum += counts[i];
            }
            double avg = (double) sum / lines.size();
            if (avg <= 1.0) continue;
            int consistent = 0;
            for (int c : counts) {
                if (c == counts[0]) consistent++;
            }
            double consistency = (double) consistent / lines.size();
            double score = consistency * 100.0 + avg;
            if (score > bestScore) {
                bestScore = score;
                bestDelim = d;
                bestCols = counts[0];
            }
        }

        boolean hasHeader = detectHeader(lines, bestDelim, quote);
        return new CsvDialect(bestDelim, quote, hasHeader, bestCols);
    }

    private static char detectQuote(List<String> lines) {
        int dq = 0, sq = 0;
        for (String l : lines) {
            for (int i = 0; i < l.length(); i++) {
                if (l.charAt(i) == '"') dq++;
                else if (l.charAt(i) == '\'') sq++;
            }
        }
        return (sq > dq && sq >= 2) ? '\'' : '"';
    }

    private static int countFields(String line, char delim, char quote) {
        int fields = 1;
        boolean inQuote = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == quote) inQuote = !inQuote;
            else if (c == delim && !inQuote) fields++;
        }
        return fields;
    }

    private static boolean detectHeader(List<String> lines, char delim, char quote) {
        if (lines.size() < 2) return false;
        String[] first = splitSimple(lines.get(0), delim, quote);
        String[] second = splitSimple(lines.get(1), delim, quote);
        int firstNonNumeric = 0;
        int secondNumeric = 0;
        for (String f : first) if (!isNumeric(f)) firstNonNumeric++;
        for (String s : second) if (isNumeric(s)) secondNumeric++;
        return firstNonNumeric == first.length && secondNumeric > 0;
    }

    private static String[] splitSimple(String line, char delim, char quote) {
        return line.replace(String.valueOf(quote), "").split("\\Q" + delim + "\\E", -1);
    }

    private static boolean isNumeric(String s) {
        String t = s.trim();
        if (t.isEmpty()) return false;
        return t.matches("[+-]?\\d+(?:\\.\\d+)?");
    }
}
