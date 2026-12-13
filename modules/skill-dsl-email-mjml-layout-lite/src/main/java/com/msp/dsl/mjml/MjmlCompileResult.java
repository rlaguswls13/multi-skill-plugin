package com.msp.dsl.mjml;

import java.util.List;
import java.util.Objects;

/**
 * Result of compiling an MJML-lite email document into responsive inline-styled HTML.
 */
public record MjmlCompileResult(String html, List<String> warnings) {

    public MjmlCompileResult {
        Objects.requireNonNull(html, "html must not be null");
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }
}
