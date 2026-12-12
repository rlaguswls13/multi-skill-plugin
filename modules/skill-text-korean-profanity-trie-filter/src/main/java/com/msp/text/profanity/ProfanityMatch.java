package com.msp.text.profanity;

import java.util.Objects;

/**
 * Represents a single banned-word match detected by {@link ProfanityTrieFilter}.
 *
 * @param matchedWord canonical banned word from the filter dictionary
 * @param matchedText exact substring from the original input (including any inserted evasion characters)
 * @param start       inclusive start index in the original input
 * @param end         exclusive end index in the original input
 */
public record ProfanityMatch(String matchedWord, String matchedText, int start, int end) {
    public ProfanityMatch {
        Objects.requireNonNull(matchedWord, "matchedWord must not be null");
        Objects.requireNonNull(matchedText, "matchedText must not be null");
        if (start < 0 || end < start) {
            throw new IllegalArgumentException("Invalid match span: [" + start + ", " + end + ")");
        }
    }
}
