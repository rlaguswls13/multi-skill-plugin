package com.msp.fmt.yamlmultidoc;

/**
 * A single YAML document extracted from a multi-document stream along with its resolved value tree.
 *
 * @param index      0-based document index in the stream
 * @param rawContent Raw YAML text of this document (without leading {@code ---} / trailing {@code ...})
 * @param resolved   Parsed Java representation ({@code Map}, {@code List}, or scalar) with anchors/aliases resolved
 */
public record YamlDocument(int index, String rawContent, Object resolved) {
}
