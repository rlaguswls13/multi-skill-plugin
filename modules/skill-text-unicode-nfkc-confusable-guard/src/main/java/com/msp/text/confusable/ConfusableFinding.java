package com.msp.text.confusable;

import java.util.Objects;

/**
 * Details a single confusable/homoglyph character detected during Unicode spoofing analysis.
 *
 * @param index        character index in the NFKC-normalized string
 * @param originalChar the confusable character encountered
 * @param mappedTo     the ASCII/Latin skeleton character(s) it visually mimics
 * @param script       the Unicode script of {@code originalChar}
 */
public record ConfusableFinding(int index, char originalChar, String mappedTo, Character.UnicodeScript script) {
    public ConfusableFinding {
        Objects.requireNonNull(mappedTo, "mappedTo must not be null");
        Objects.requireNonNull(script, "script must not be null");
        if (index < 0) {
            throw new IllegalArgumentException("index must be >= 0");
        }
    }
}
