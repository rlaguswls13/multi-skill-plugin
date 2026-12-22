package com.msp.sys.sidediff;

import java.util.List;
import java.util.Objects;

/**
 * Renders two text inputs in a fixed-width side-by-side terminal diff table with
 * change markers ({@code =} equal, {@code |} modified, {@code <} deleted, {@code >} added)
 * and optional ANSI color highlighting.
 */
public final class CliSideBySideDiffViewer {

    private static final String ANSI_RED = "\u001B[31m";
    private static final String ANSI_GREEN = "\u001B[32m";
    private static final String ANSI_YELLOW = "\u001B[33m";
    private static final String ANSI_RESET = "\u001B[0m";

    private CliSideBySideDiffViewer() {}

    public static String render(String leftText, String rightText, int columnWidth, boolean ansiColor) {
        Objects.requireNonNull(leftText, "leftText cannot be null");
        Objects.requireNonNull(rightText, "rightText cannot be null");
        if (columnWidth < 4) {
            throw new IllegalArgumentException("columnWidth must be >= 4");
        }
        List<String> left = leftText.isEmpty() ? List.of() : List.of(leftText.replace("\r\n", "\n").split("\n", -1));
        List<String> right = rightText.isEmpty() ? List.of() : List.of(rightText.replace("\r\n", "\n").split("\n", -1));
        int maxLines = Math.max(left.size(), right.size());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < maxLines; i++) {
            String l = i < left.size() ? left.get(i) : null;
            String r = i < right.size() ? right.get(i) : null;
            char marker;
            String color = "";
            if (l != null && r != null) {
                if (l.equals(r)) {
                    marker = ' ';
                } else {
                    marker = '|';
                    color = ANSI_YELLOW;
                }
            } else if (l != null) {
                marker = '<';
                color = ANSI_RED;
            } else {
                marker = '>';
                color = ANSI_GREEN;
            }
            String row = padOrTruncate(l == null ? "" : l, columnWidth)
                    + " " + marker + " "
                    + padOrTruncate(r == null ? "" : r, columnWidth);
            if (ansiColor && !color.isEmpty()) {
                sb.append(color).append(row).append(ANSI_RESET);
            } else {
                sb.append(row);
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private static String padOrTruncate(String s, int width) {
        if (s.length() > width) {
            return s.substring(0, width - 1) + "~";
        }
        return s + " ".repeat(width - s.length());
    }
}
