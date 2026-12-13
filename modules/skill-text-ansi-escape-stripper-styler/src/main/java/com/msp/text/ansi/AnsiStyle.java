package com.msp.text.ansi;

/**
 * Immutable snapshot of active ANSI SGR text attributes for a parsed span.
 *
 * @param bold           SGR 1
 * @param dim            SGR 2
 * @param italic         SGR 3
 * @param underline      SGR 4
 * @param strikethrough  SGR 9
 * @param foregroundCode active foreground SGR parameter (e.g. {@code "31"}, {@code "38;5;208"}, {@code "38;2;255;0;128"}), or {@code null}
 * @param backgroundCode active background SGR parameter (e.g. {@code "44"}, {@code "48;5;236"}, {@code "48;2;10;20;30"}), or {@code null}
 */
public record AnsiStyle(
        boolean bold,
        boolean dim,
        boolean italic,
        boolean underline,
        boolean strikethrough,
        String foregroundCode,
        String backgroundCode) {

    public static final AnsiStyle PLAIN = new AnsiStyle(false, false, false, false, false, null, null);

    public boolean isPlain() {
        return equals(PLAIN);
    }
}
