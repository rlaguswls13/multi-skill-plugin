package com.msp.text.ansi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Zero-dependency ANSI terminal escape sequence stripper (CSI/OSC), SGR styled-span parser,
 * and fluent ANSI styler factory.
 */
public final class AnsiEscapeUtils {

    private static final char ESC = '\u001B';

    private AnsiEscapeUtils() {
    }

    /**
     * Creates a new fluent {@link AnsiStyler} builder.
     */
    public static AnsiStyler style() {
        return new AnsiStyler();
    }

    /**
     * Strips all ANSI CSI ({@code ESC[...}), OSC ({@code ESC]...BEL/ST}), and 2-byte ESC sequences.
     */
    public static String strip(String text) {
        Objects.requireNonNull(text, "text must not be null");
        if (text.indexOf(ESC) < 0) {
            return text;
        }

        StringBuilder out = new StringBuilder(text.length());
        int len = text.length();
        int i = 0;

        while (i < len) {
            if (text.charAt(i) == ESC) {
                int next = findEscapeEnd(text, i);
                if (next > i) {
                    i = next;
                    continue;
                }
            }
            out.append(text.charAt(i));
            i++;
        }
        return out.toString();
    }

    /**
     * Returns {@code true} if {@code text} contains at least one ANSI escape sequence.
     */
    public static boolean containsAnsi(String text) {
        Objects.requireNonNull(text, "text must not be null");
        int idx = text.indexOf(ESC);
        while (idx >= 0) {
            if (findEscapeEnd(text, idx) > idx) {
                return true;
            }
            idx = text.indexOf(ESC, idx + 1);
        }
        return false;
    }

    /**
     * Returns the character length of {@code text} after stripping all ANSI escape sequences.
     */
    public static int visibleLength(String text) {
        return strip(text).length();
    }

    /**
     * Parses {@code text} into an unmodifiable list of {@link AnsiSpan} runs with resolved
     * {@link AnsiStyle} attributes (SGR bold, dim, italic, underline, strikethrough, 16-color,
     * 256-color, and 24-bit RGB foreground/background). Non-SGR CSI/OSC sequences are stripped.
     */
    public static List<AnsiSpan> parseSpans(String text) {
        Objects.requireNonNull(text, "text must not be null");
        if (text.isEmpty()) {
            return List.of();
        }

        List<AnsiSpan> spans = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();
        AnsiStyle currentStyle = AnsiStyle.PLAIN;

        int len = text.length();
        int i = 0;

        while (i < len) {
            if (text.charAt(i) == ESC) {
                int end = findEscapeEnd(text, i);
                if (end > i) {
                    // Check if SGR sequence: ESC [ <params> m
                    if (end - i >= 3 && text.charAt(i + 1) == '[' && text.charAt(end - 1) == 'm') {
                        String params = text.substring(i + 2, end - 1);
                        AnsiStyle nextStyle = applySgr(currentStyle, params);
                        if (!nextStyle.equals(currentStyle)) {
                            flushSpan(spans, buffer, currentStyle);
                            currentStyle = nextStyle;
                        }
                    }
                    i = end;
                    continue;
                }
            }
            buffer.append(text.charAt(i));
            i++;
        }

        flushSpan(spans, buffer, currentStyle);
        return Collections.unmodifiableList(spans);
    }

    private static void flushSpan(List<AnsiSpan> spans, StringBuilder buffer, AnsiStyle style) {
        if (buffer.length() == 0) {
            return;
        }
        String chunk = buffer.toString();
        buffer.setLength(0);
        if (!spans.isEmpty() && spans.get(spans.size() - 1).style().equals(style)) {
            AnsiSpan prev = spans.get(spans.size() - 1);
            spans.set(spans.size() - 1, new AnsiSpan(prev.text() + chunk, style));
        } else {
            spans.add(new AnsiSpan(chunk, style));
        }
    }

    private static AnsiStyle applySgr(AnsiStyle current, String params) {
        if (params.isEmpty()) {
            return AnsiStyle.PLAIN;
        }
        String[] parts = params.split(";", -1);
        boolean bold = current.bold();
        boolean dim = current.dim();
        boolean italic = current.italic();
        boolean underline = current.underline();
        boolean strikethrough = current.strikethrough();
        String fg = current.foregroundCode();
        String bg = current.backgroundCode();

        int idx = 0;
        while (idx < parts.length) {
            int code = parseSgrInt(parts[idx]);
            switch (code) {
                case 0 -> {
                    bold = false;
                    dim = false;
                    italic = false;
                    underline = false;
                    strikethrough = false;
                    fg = null;
                    bg = null;
                }
                case 1 -> bold = true;
                case 2 -> dim = true;
                case 3 -> italic = true;
                case 4 -> underline = true;
                case 9 -> strikethrough = true;
                case 22 -> {
                    bold = false;
                    dim = false;
                }
                case 23 -> italic = false;
                case 24 -> underline = false;
                case 29 -> strikethrough = false;
                case 39 -> fg = null;
                case 49 -> bg = null;
                case 38 -> {
                    if (idx + 2 < parts.length && "5".equals(parts[idx + 1])) {
                        fg = "38;5;" + parts[idx + 2];
                        idx += 2;
                    } else if (idx + 4 < parts.length && "2".equals(parts[idx + 1])) {
                        fg = "38;2;" + parts[idx + 2] + ";" + parts[idx + 3] + ";" + parts[idx + 4];
                        idx += 4;
                    }
                }
                case 48 -> {
                    if (idx + 2 < parts.length && "5".equals(parts[idx + 1])) {
                        bg = "48;5;" + parts[idx + 2];
                        idx += 2;
                    } else if (idx + 4 < parts.length && "2".equals(parts[idx + 1])) {
                        bg = "48;2;" + parts[idx + 2] + ";" + parts[idx + 3] + ";" + parts[idx + 4];
                        idx += 4;
                    }
                }
                default -> {
                    if ((code >= 30 && code <= 37) || (code >= 90 && code <= 97)) {
                        fg = String.valueOf(code);
                    } else if ((code >= 40 && code <= 47) || (code >= 100 && code <= 107)) {
                        bg = String.valueOf(code);
                    }
                }
            }
            idx++;
        }
        return new AnsiStyle(bold, dim, italic, underline, strikethrough, fg, bg);
    }

    private static int parseSgrInt(String token) {
        if (token.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(token);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static int findEscapeEnd(String text, int start) {
        int len = text.length();
        if (start + 1 >= len || text.charAt(start) != ESC) {
            return start;
        }
        char second = text.charAt(start + 1);
        // CSI: ESC [ ... final byte (0x40..0x7E)
        if (second == '[') {
            int i = start + 2;
            while (i < len) {
                char c = text.charAt(i);
                if (c >= 0x40 && c <= 0x7E) {
                    return i + 1;
                }
                i++;
            }
            return len;
        }
        // OSC: ESC ] ... (BEL 0x07 or ST ESC \)
        if (second == ']') {
            int i = start + 2;
            while (i < len) {
                char c = text.charAt(i);
                if (c == '\u0007') {
                    return i + 1;
                }
                if (c == ESC && i + 1 < len && text.charAt(i + 1) == '\\') {
                    return i + 2;
                }
                i++;
            }
            return len;
        }
        // Standard 2-byte ESC sequence (e.g. ESC c, ESC 7, ESC 8, ESC M)
        if (second >= 0x30 && second <= 0x7E) {
            return start + 2;
        }
        return start;
    }
}
