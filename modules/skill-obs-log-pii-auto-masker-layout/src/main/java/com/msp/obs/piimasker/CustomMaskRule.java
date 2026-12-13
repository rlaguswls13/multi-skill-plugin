package com.msp.obs.piimasker;

import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Custom regex-based masking rule registered in {@link PiiMaskerConfig}.
 */
public record CustomMaskRule(
        String name,
        Pattern pattern,
        Function<String, String> replacer
) {
    public CustomMaskRule {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be null or blank");
        }
        Objects.requireNonNull(pattern, "pattern must not be null");
        Objects.requireNonNull(replacer, "replacer must not be null");
    }

    public static CustomMaskRule staticReplacement(String name, String regex, String replacement) {
        Objects.requireNonNull(regex, "regex must not be null");
        Objects.requireNonNull(replacement, "replacement must not be null");
        return new CustomMaskRule(name, Pattern.compile(regex), ignored -> replacement);
    }
}
