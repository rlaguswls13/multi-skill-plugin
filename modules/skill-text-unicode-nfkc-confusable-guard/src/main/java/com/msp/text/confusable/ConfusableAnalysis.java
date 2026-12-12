package com.msp.text.confusable;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Result of analyzing a string for Unicode NFKC normalization, mixed-script usage,
 * and homoglyph/confusable spoofing attacks.
 */
public record ConfusableAnalysis(
        String original,
        String nfkcNormalized,
        String skeleton,
        Set<Character.UnicodeScript> scripts,
        boolean mixedScript,
        boolean hasConfusableChars,
        List<ConfusableFinding> findings
) {
    public ConfusableAnalysis {
        Objects.requireNonNull(original, "original must not be null");
        Objects.requireNonNull(nfkcNormalized, "nfkcNormalized must not be null");
        Objects.requireNonNull(skeleton, "skeleton must not be null");
        Objects.requireNonNull(scripts, "scripts must not be null");
        Objects.requireNonNull(findings, "findings must not be null");
    }

    /**
     * Returns {@code true} if the string exhibits confusable homoglyph characters or dangerous
     * Latin + Cyrillic/Greek script mixing.
     */
    public boolean isSuspicious() {
        if (hasConfusableChars) {
            return true;
        }
        return scripts.contains(Character.UnicodeScript.LATIN)
                && (scripts.contains(Character.UnicodeScript.CYRILLIC)
                || scripts.contains(Character.UnicodeScript.GREEK));
    }
}
