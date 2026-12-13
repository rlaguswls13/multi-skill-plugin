package com.msp.fmt.yamljson;

import java.util.List;

/**
 * Parsed YAML document value paired with extracted {@link YamlComment} metadata.
 */
public record YamlDocumentWithComments(Object value, List<YamlComment> comments) {
    public YamlDocumentWithComments {
        comments = List.copyOf(comments);
    }
}
