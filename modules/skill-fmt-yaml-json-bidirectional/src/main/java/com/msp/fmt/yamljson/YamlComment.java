package com.msp.fmt.yamljson;

import java.util.Objects;

/**
 * Extracted or attached YAML comment metadata linked to an RFC 6901 JSON Pointer path.
 *
 * @param jsonPointer RFC 6901 JSON Pointer (empty string {@code ""} for document header comments,
 *                    or {@code /database/host} for key-level comments)
 * @param text        Comment text without the leading {@code #}
 * @param inline      {@code true} if the comment appeared inline on the same line as the entry;
 *                    {@code false} if it appeared on a preceding line
 */
public record YamlComment(String jsonPointer, String text, boolean inline) {
    public YamlComment {
        Objects.requireNonNull(jsonPointer, "jsonPointer must not be null");
        Objects.requireNonNull(text, "text must not be null");
    }
}
