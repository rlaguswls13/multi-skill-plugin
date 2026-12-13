package com.msp.fmt.yamljson;

/**
 * Formatting options for bidirectional YAML <-> JSON conversion.
 */
public record YamlJsonOptions(int indentSpaces, boolean prettyJson, boolean preserveComments) {

    public YamlJsonOptions {
        if (indentSpaces < 1 || indentSpaces > 8) {
            throw new IllegalArgumentException("indentSpaces must be between 1 and 8");
        }
    }

    public static YamlJsonOptions defaults() {
        return new YamlJsonOptions(2, true, true);
    }

    public static YamlJsonOptions compactJson() {
        return new YamlJsonOptions(2, false, false);
    }
}
