package com.msp.text.ansi;

/**
 * A contiguous run of visible text sharing the same {@link AnsiStyle}.
 */
public record AnsiSpan(String text, AnsiStyle style) {
}
