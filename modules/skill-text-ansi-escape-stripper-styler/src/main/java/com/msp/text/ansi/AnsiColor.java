package com.msp.text.ansi;

/**
 * Standard and bright 16-color ANSI SGR foreground/background color codes.
 */
public enum AnsiColor {
    BLACK(30, 40),
    RED(31, 41),
    GREEN(32, 42),
    YELLOW(33, 43),
    BLUE(34, 44),
    MAGENTA(35, 45),
    CYAN(36, 46),
    WHITE(37, 47),
    BRIGHT_BLACK(90, 100),
    BRIGHT_RED(91, 101),
    BRIGHT_GREEN(92, 102),
    BRIGHT_YELLOW(93, 103),
    BRIGHT_BLUE(94, 104),
    BRIGHT_MAGENTA(95, 105),
    BRIGHT_CYAN(96, 106),
    BRIGHT_WHITE(97, 107);

    private final int fgCode;
    private final int bgCode;

    AnsiColor(int fgCode, int bgCode) {
        this.fgCode = fgCode;
        this.bgCode = bgCode;
    }

    public int fgCode() {
        return fgCode;
    }

    public int bgCode() {
        return bgCode;
    }
}
