package com.msp.text.emoji;

/**
 * Represents a detected Unicode emoji sequence inside a source string.
 *
 * @param emoji     the matched Unicode emoji sequence
 * @param start     inclusive UTF-16 start index in the source string
 * @param end       exclusive UTF-16 end index in the source string
 * @param shortcode canonical {@code :shortcode:} if registered, or {@code null} if unknown
 */
public record EmojiMatch(String emoji, int start, int end, String shortcode) {
}
