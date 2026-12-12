package com.msp.dsl.jqlite;

import java.util.List;
import java.util.Optional;

/**
 * A compiled, immutable jq-lite filter that produces a stream ({@link List}) of outputs for any input.
 */
public final class JqFilter {

    private final String source;
    private final JqLiteEngine.Node root;

    JqFilter(String source, JqLiteEngine.Node root) {
        this.source = source;
        this.root = root;
    }

    public String source() {
        return source;
    }

    public List<Object> apply(Object input) {
        return JqLiteEngine.evalNode(root, input);
    }

    public Optional<Object> applyFirst(Object input) {
        List<Object> results = apply(input);
        return results.isEmpty() ? Optional.empty() : Optional.ofNullable(results.get(0));
    }
}
