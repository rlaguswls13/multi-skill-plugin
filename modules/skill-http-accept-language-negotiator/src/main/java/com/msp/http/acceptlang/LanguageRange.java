package com.msp.http.acceptlang;

import java.util.Objects;

/**
 * Represents a single language range and quality value (q=0.0..1.0) parsed from an RFC 9110 Accept-Language header.
 */
public record LanguageRange(
        String tag,
        double quality,
        int originalIndex
) {
    public LanguageRange {
        Objects.requireNonNull(tag, "tag");
        if (tag.isBlank()) {
            throw new IllegalArgumentException("Language tag must not be blank");
        }
        if (Double.isNaN(quality) || quality < 0.0 || quality > 1.0) {
            throw new IllegalArgumentException("Quality value must be within [0.0, 1.0], got: " + quality);
        }
    }

    public boolean isWildcard() {
        return "*".equals(tag);
    }

    public boolean isRejected() {
        return quality == 0.0;
    }

    public String primaryLanguage() {
        int dash = tag.indexOf('-');
        return dash >= 0 ? tag.substring(0, dash) : tag;
    }
}
