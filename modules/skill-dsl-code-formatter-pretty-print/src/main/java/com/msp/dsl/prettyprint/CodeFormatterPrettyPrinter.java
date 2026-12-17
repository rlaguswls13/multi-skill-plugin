package com.msp.dsl.prettyprint;

/**
 * Pure Java brace-delimited code pretty-printer and indentation normalizer.
 * Preserves string literals while indenting {@code { ... }} blocks cleanly.
 */
public final class CodeFormatterPrettyPrinter {

    private CodeFormatterPrettyPrinter() {
    }

    public static String format(String source, int indentSpaces) {
        if (source == null) throw new IllegalArgumentException("source must not be null");
        if (indentSpaces < 1 || indentSpaces > 8) throw new IllegalArgumentException("indentSpaces must be 1..8");

        StringBuilder out = new StringBuilder();
        String indentUnit = " ".repeat(indentSpaces);
        int depth = 0;
        boolean inString = false;
        boolean atLineStart = true;

        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            if (inString) {
                out.append(c);
                if (c == '\\' && i + 1 < source.length()) {
                    out.append(source.charAt(++i));
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                if (atLineStart) {
                    out.append(indentUnit.repeat(depth));
                    atLineStart = false;
                }
                out.append(c);
                inString = true;
            } else if (c == '{') {
                trimTrailingSpaces(out);
                if (!atLineStart && !out.isEmpty() && out.charAt(out.length() - 1) != '\n') {
                    out.append(' ');
                } else if (atLineStart) {
                    out.append(indentUnit.repeat(depth));
                }
                out.append("{\n");
                depth++;
                atLineStart = true;
            } else if (c == '}') {
                depth = Math.max(0, depth - 1);
                trimTrailingSpaces(out);
                if (!out.isEmpty() && out.charAt(out.length() - 1) != '\n') {
                    out.append('\n');
                }
                out.append(indentUnit.repeat(depth)).append("}\n");
                atLineStart = true;
            } else if (c == ';') {
                out.append(";\n");
                atLineStart = true;
            } else if (c == '\n' || c == '\r') {
                if (!atLineStart) {
                    trimTrailingSpaces(out);
                    out.append('\n');
                    atLineStart = true;
                }
            } else if (Character.isWhitespace(c)) {
                if (!atLineStart && !out.isEmpty() && out.charAt(out.length() - 1) != ' ') {
                    out.append(' ');
                }
            } else {
                if (atLineStart) {
                    out.append(indentUnit.repeat(depth));
                    atLineStart = false;
                }
                out.append(c);
            }
        }
        return out.toString().trim();
    }

    private static void trimTrailingSpaces(StringBuilder sb) {
        while (!sb.isEmpty() && sb.charAt(sb.length() - 1) == ' ') {
            sb.setLength(sb.length() - 1);
        }
    }
}
