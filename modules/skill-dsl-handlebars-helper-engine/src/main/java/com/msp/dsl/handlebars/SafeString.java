package com.msp.dsl.handlebars;

import java.util.Objects;

/**
 * Marks a rendered string as already HTML-safe so double-mustache interpolation
 * ({@code {{helper ...}}}) will not escape it again.
 */
public record SafeString(String value) {

    public SafeString {
        Objects.requireNonNull(value, "value must not be null");
    }

    @Override
    public String toString() {
        return value;
    }
}
