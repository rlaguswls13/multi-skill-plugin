package com.msp.text.ansi;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Fluent builder for styling terminal strings with ANSI SGR sequences
 * (bold, dim, italic, underline, strikethrough, 16-color, 256-color, and 24-bit RGB).
 */
public final class AnsiStyler {

    private static final String RESET = "\u001B[0m";

    private boolean bold;
    private boolean dim;
    private boolean italic;
    private boolean underline;
    private boolean strikethrough;
    private String fgCode;
    private String bgCode;

    AnsiStyler() {
    }

    public AnsiStyler bold() {
        this.bold = true;
        return this;
    }

    public AnsiStyler dim() {
        this.dim = true;
        return this;
    }

    public AnsiStyler italic() {
        this.italic = true;
        return this;
    }

    public AnsiStyler underline() {
        this.underline = true;
        return this;
    }

    public AnsiStyler strikethrough() {
        this.strikethrough = true;
        return this;
    }

    public AnsiStyler fg(AnsiColor color) {
        Objects.requireNonNull(color, "color must not be null");
        this.fgCode = String.valueOf(color.fgCode());
        return this;
    }

    public AnsiStyler bg(AnsiColor color) {
        Objects.requireNonNull(color, "color must not be null");
        this.bgCode = String.valueOf(color.bgCode());
        return this;
    }

    public AnsiStyler fg256(int colorIndex) {
        validateByte(colorIndex, "colorIndex");
        this.fgCode = "38;5;" + colorIndex;
        return this;
    }

    public AnsiStyler bg256(int colorIndex) {
        validateByte(colorIndex, "colorIndex");
        this.bgCode = "48;5;" + colorIndex;
        return this;
    }

    public AnsiStyler fgRgb(int r, int g, int b) {
        validateRgb(r, g, b);
        this.fgCode = "38;2;" + r + ";" + g + ";" + b;
        return this;
    }

    public AnsiStyler bgRgb(int r, int g, int b) {
        validateRgb(r, g, b);
        this.bgCode = "48;2;" + r + ";" + g + ";" + b;
        return this;
    }

    /**
     * Returns the opening ANSI SGR escape sequence (or empty string if no styles were configured).
     */
    public String openSequence() {
        List<String> codes = new ArrayList<>();
        if (bold) {
            codes.add("1");
        }
        if (dim) {
            codes.add("2");
        }
        if (italic) {
            codes.add("3");
        }
        if (underline) {
            codes.add("4");
        }
        if (strikethrough) {
            codes.add("9");
        }
        if (fgCode != null) {
            codes.add(fgCode);
        }
        if (bgCode != null) {
            codes.add(bgCode);
        }
        if (codes.isEmpty()) {
            return "";
        }
        return "\u001B[" + String.join(";", codes) + "m";
    }

    /**
     * Wraps {@code text} with the configured ANSI SGR escape sequence and a trailing reset ({@code ESC[0m}).
     */
    public String apply(String text) {
        Objects.requireNonNull(text, "text must not be null");
        String open = openSequence();
        if (open.isEmpty() || text.isEmpty()) {
            return text;
        }
        return open + text + RESET;
    }

    private static void validateRgb(int r, int g, int b) {
        validateByte(r, "r");
        validateByte(g, "g");
        validateByte(b, "b");
    }

    private static void validateByte(int value, String name) {
        if (value < 0 || value > 255) {
            throw new IllegalArgumentException(name + " must be in range 0..255: " + value);
        }
    }
}
