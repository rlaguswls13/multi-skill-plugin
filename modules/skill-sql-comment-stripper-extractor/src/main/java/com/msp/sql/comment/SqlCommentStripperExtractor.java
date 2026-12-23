package com.msp.sql.comment;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Strips SQL line (-- ...) and block (/* ... *&#47;) comments while preserving string literals,
 * and extracts optimizer hints (/*+ ... *&#47;).
 */
public final class SqlCommentStripperExtractor {

    public record StripResult(String strippedSql, List<String> optimizerHints, List<String> removedComments) {
    }

    private SqlCommentStripperExtractor() {
    }

    public static StripResult stripAndExtract(String sql) {
        Objects.requireNonNull(sql, "sql must not be null");
        StringBuilder out = new StringBuilder(sql.length());
        List<String> hints = new ArrayList<>();
        List<String> comments = new ArrayList<>();
        int n = sql.length();
        boolean inSingle = false;
        boolean inDouble = false;

        for (int i = 0; i < n; i++) {
            char c = sql.charAt(i);
            char next = (i + 1 < n) ? sql.charAt(i + 1) : '\0';

            if (!inDouble && c == '\'') {
                out.append(c);
                if (inSingle && next == '\'') {
                    out.append(next);
                    i++;
                } else {
                    inSingle = !inSingle;
                }
                continue;
            }
            if (!inSingle && c == '"') {
                inDouble = !inDouble;
                out.append(c);
                continue;
            }
            if (!inSingle && !inDouble) {
                if (c == '-' && next == '-') {
                    int end = sql.indexOf('\n', i + 2);
                    if (end < 0) end = n;
                    comments.add(sql.substring(i + 2, end).trim());
                    i = end - 1;
                    continue;
                }
                if (c == '/' && next == '*') {
                    int close = sql.indexOf("*/", i + 2);
                    if (close < 0) close = n;
                    String inner = sql.substring(i + 2, close);
                    if (inner.startsWith("+")) {
                        hints.add(inner.substring(1).trim());
                    } else {
                        comments.add(inner.trim());
                    }
                    out.append(' ');
                    i = (close < n) ? close + 1 : n - 1;
                    continue;
                }
            }
            out.append(c);
        }
        String normalized = out.toString().replaceAll("[ \\t]+", " ").trim();
        return new StripResult(normalized, List.copyOf(hints), List.copyOf(comments));
    }
}
